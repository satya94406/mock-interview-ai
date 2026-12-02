package com.margdarshak.mockinterview.service;

import com.margdarshak.mockinterview.domain.Answer;
import com.margdarshak.mockinterview.domain.AnswerStatus;
import com.margdarshak.mockinterview.domain.Evaluation;
import com.margdarshak.mockinterview.domain.EvaluationStatus;
import com.margdarshak.mockinterview.domain.InterviewSession;
import com.margdarshak.mockinterview.domain.SessionQuestion;
import com.margdarshak.mockinterview.dto.ReportResponse;
import com.margdarshak.mockinterview.llm.AnswerEvaluator;
import com.margdarshak.mockinterview.repository.AnswerRepository;
import com.margdarshak.mockinterview.repository.EvaluationRepository;
import com.margdarshak.mockinterview.repository.InterviewSessionRepository;
import com.margdarshak.mockinterview.web.ApiException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

import java.time.Instant;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ConcurrentMap;

@Service
public class EvaluationService {

    private static final Logger log = LoggerFactory.getLogger(EvaluationService.class);

    private final InterviewSessionRepository sessions;
    private final AnswerRepository answers;
    private final EvaluationRepository evaluations;
    private final AnswerEvaluator evaluator;
    private final ReportService reports;
    private final TransactionTemplate tx;
    private final ConcurrentMap<UUID, Object> locks = new ConcurrentHashMap<>();

    public EvaluationService(InterviewSessionRepository sessions, AnswerRepository answers,
            EvaluationRepository evaluations, AnswerEvaluator evaluator,
            ReportService reports, PlatformTransactionManager transactionManager) {
        this.sessions = sessions;
        this.answers = answers;
        this.evaluations = evaluations;
        this.evaluator = evaluator;
        this.reports = reports;
        this.tx = new TransactionTemplate(transactionManager);
    }

    private record Task(UUID answerId, AnswerEvaluator.Input input) {
    }

    public ReportResponse evaluate(UUID sessionId) {
        Object lock = locks.computeIfAbsent(sessionId, id -> new Object());
        synchronized (lock) {
            List<Task> tasks = Objects.requireNonNull(tx.execute(status -> loadPending(sessionId)));
            log.info("Evaluating {} answer(s) for session {}", tasks.size(), sessionId);

            for (Task task : tasks) {
                AnswerEvaluator.Outcome outcome = evaluator.evaluate(task.input());
                tx.executeWithoutResult(status -> save(task.answerId(), outcome));
            }
            tx.executeWithoutResult(status -> finalizeSession(sessionId));
        }
        return reports.buildReport(sessionId);
    }

    private List<Task> loadPending(UUID sessionId) {
        InterviewSession session = sessions.findById(sessionId)
                .orElseThrow(() -> ApiException.notFound("Interview session not found."));
        if (!session.isFinished()) {
            throw ApiException.conflict("The interview is still in progress.");
        }

        Map<UUID, Answer> answerByQuestion = new HashMap<>();
        for (Answer a : answers.findBySessionQuestion_Session_Id(sessionId)) {
            answerByQuestion.put(a.getSessionQuestion().getId(), a);
        }

        List<Task> tasks = new ArrayList<>();
        for (SessionQuestion q : session.getQuestions()) {
            Answer a = answerByQuestion.get(q.getId());
            if (a == null || a.getStatus() != AnswerStatus.ANSWERED) {
                continue;
            }
            Optional<Evaluation> existing = evaluations.findByAnswer_Id(a.getId());
            if (existing.isPresent() && existing.get().getStatus() != EvaluationStatus.FAILED) {
                continue;
            }
            tasks.add(new Task(a.getId(), new AnswerEvaluator.Input(q.getText(), q.getCategory(), q.getTopic(),
                    q.getDifficulty(), q.getReferencePoints(), a.getTranscript())));
        }
        return tasks;
    }

    private void save(UUID answerId, AnswerEvaluator.Outcome outcome) {
        Answer answer = answers.getReferenceById(answerId);
        Evaluation evaluation = evaluations.findByAnswer_Id(answerId).orElseGet(() -> new Evaluation(answer));
        evaluation.update(outcome.status(), outcome.accuracy(), outcome.depth(), outcome.clarity(),
                outcome.relevance(), outcome.communication(), outcome.feedback(),
                outcome.improvementTip(), outcome.note());
        evaluations.save(evaluation);
    }

    private void finalizeSession(UUID sessionId) {
        InterviewSession session = sessions.findById(sessionId)
                .orElseThrow(() -> ApiException.notFound("Interview session not found."));
        List<Evaluation> all = evaluations.findByAnswer_SessionQuestion_Session_Id(sessionId);
        session.setOverallScore(ReportService.overallScore(all));
        boolean anyFailed = all.stream().anyMatch(e -> e.getStatus() == EvaluationStatus.FAILED);
        session.setEvaluatedAt(anyFailed ? null : Instant.now());
    }
}
