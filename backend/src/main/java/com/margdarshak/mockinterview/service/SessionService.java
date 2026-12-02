package com.margdarshak.mockinterview.service;

import com.margdarshak.mockinterview.domain.Answer;
import com.margdarshak.mockinterview.domain.AnswerStatus;
import com.margdarshak.mockinterview.domain.InterviewSession;
import com.margdarshak.mockinterview.domain.SessionQuestion;
import com.margdarshak.mockinterview.domain.SessionStatus;
import com.margdarshak.mockinterview.dto.AnswerRequest;
import com.margdarshak.mockinterview.dto.CreateSessionRequest;
import com.margdarshak.mockinterview.dto.SessionResponse;
import com.margdarshak.mockinterview.dto.SessionSummary;
import com.margdarshak.mockinterview.dto.TopicInfo;
import com.margdarshak.mockinterview.provider.QuestionDto;
import com.margdarshak.mockinterview.provider.QuestionProvider;
import com.margdarshak.mockinterview.repository.AnswerRepository;
import com.margdarshak.mockinterview.repository.InterviewSessionRepository;
import com.margdarshak.mockinterview.web.ApiException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

@Service
public class SessionService {

    private static final int DEFAULT_QUESTION_COUNT = 5;

    private final InterviewSessionRepository sessions;
    private final AnswerRepository answers;
    private final QuestionProvider questionProvider;

    public SessionService(InterviewSessionRepository sessions, AnswerRepository answers,
            QuestionProvider questionProvider) {
        this.sessions = sessions;
        this.answers = answers;
        this.questionProvider = questionProvider;
    }

    public List<TopicInfo> listTopics() {
        return questionProvider.listTopics();
    }

    @Transactional
    public SessionResponse create(CreateSessionRequest request, String anonUserId) {
        int requested = request.questionCount() == null ? DEFAULT_QUESTION_COUNT : request.questionCount();
        List<String> topics = request.topics().stream().map(String::trim).filter(t -> !t.isEmpty()).distinct().toList();
        if (topics.isEmpty()) {
            throw ApiException.badRequest("Select at least one topic.");
        }

        List<QuestionDto> picked = questionProvider.findQuestions(topics, request.difficulty(), requested);
        if (picked.isEmpty()) {
            throw ApiException
                    .badRequest("No questions match that topic and difficulty. Try another difficulty or topic.");
        }

        String role = request.role() == null || request.role().isBlank() ? null : request.role().trim();
        InterviewSession session = new InterviewSession(anonUserId, role, topics, request.difficulty());
        int order = 0;
        for (QuestionDto q : picked) {
            session.addQuestion(new SessionQuestion(order++, q.text(), q.category(), q.difficulty(),
                    q.topic(), q.referencePoints(), q.id()));
        }
        sessions.save(session);

        String notice = picked.size() < requested
                ? "Only " + picked.size() + " question(s) match your selection, so the interview has " + picked.size()
                        + "."
                : null;
        return toResponse(session, notice);
    }

    @Transactional(readOnly = true)
    public SessionResponse get(UUID id) {
        return toResponse(load(id), null);
    }

    @Transactional(readOnly = true)
    public List<SessionSummary> listRecent(String anonUserId) {
        return sessions.findTop10ByAnonUserIdOrderByCreatedAtDesc(anonUserId).stream()
                .map(s -> new SessionSummary(s.getId(), s.getRole(), List.copyOf(s.getTopics()), s.getDifficulty(),
                        s.getStatus(),
                        s.getQuestionCount(), s.getCreatedAt(), s.getOverallScore()))
                .toList();
    }

    @Transactional
    public SessionResponse submitAnswer(UUID sessionId, AnswerRequest request) {
        InterviewSession session = load(sessionId);

        Optional<Answer> byKey = answers.findByIdempotencyKey(request.idempotencyKey());
        if (byKey.isPresent()) {
            UUID owner = byKey.get().getSessionQuestion().getSession().getId();
            if (!owner.equals(sessionId)) {
                throw ApiException.conflict("That idempotency key was already used.");
            }
            return toResponse(session, null);
        }

        if (session.isFinished()) {
            throw ApiException.conflict("This interview has already finished.");
        }

        SessionQuestion question = session.getQuestions().stream()
                .filter(q -> q.getId().equals(request.questionId()))
                .findFirst()
                .orElseThrow(() -> ApiException.badRequest("That question does not belong to this interview."));

        if (answers.findBySessionQuestion_Id(question.getId()).isPresent()) {
            return toResponse(session, null);
        }
        if (question.getOrderIndex() != session.getCurrentIndex()) {
            throw ApiException.conflict("That is not the current question. Reload to continue where you left off.");
        }

        String transcript = request.transcript() == null ? null : request.transcript().trim();
        if (!request.skipped() && (transcript == null || transcript.isEmpty())) {
            throw ApiException.badRequest("The answer is empty. Record or type an answer, or skip the question.");
        }

        answers.save(new Answer(question,
                request.skipped() ? AnswerStatus.SKIPPED : AnswerStatus.ANSWERED,
                request.skipped() ? null : transcript,
                request.durationSec(),
                request.idempotencyKey()));

        session.setCurrentIndex(question.getOrderIndex() + 1);
        if (session.getStatus() == SessionStatus.CREATED) {
            session.setStatus(SessionStatus.IN_PROGRESS);
        }
        if (session.getCurrentIndex() >= session.getQuestionCount()) {
            session.setStatus(SessionStatus.COMPLETED);
            session.setCompletedAt(Instant.now());
        }
        return toResponse(session, null);
    }

    @Transactional
    public SessionResponse end(UUID sessionId) {
        InterviewSession session = load(sessionId);
        if (!session.isFinished()) {
            session.setStatus(SessionStatus.ENDED_EARLY);
            session.setCompletedAt(Instant.now());
        }
        return toResponse(session, null);
    }

    private InterviewSession load(UUID id) {
        return sessions.findById(id).orElseThrow(() -> ApiException.notFound("Interview session not found."));
    }

    private SessionResponse toResponse(InterviewSession session, String notice) {
        Map<UUID, Answer> answerByQuestion = new HashMap<>();
        for (Answer a : answers.findBySessionQuestion_Session_Id(session.getId())) {
            answerByQuestion.put(a.getSessionQuestion().getId(), a);
        }
        List<SessionResponse.QuestionView> views = session.getQuestions().stream().map(q -> {
            Answer a = answerByQuestion.get(q.getId());
            return new SessionResponse.QuestionView(q.getId(), q.getOrderIndex(), q.getText(), q.getCategory(),
                    q.getDifficulty(), q.getTopic(),
                    a == null ? null : a.getStatus().name(),
                    a == null ? null : a.getTranscript());
        }).toList();

        return new SessionResponse(session.getId(), session.getRole(), List.copyOf(session.getTopics()),
                session.getDifficulty(),
                session.getQuestionCount(), session.getStatus(), session.getCurrentIndex(),
                session.getCreatedAt(), session.getCompletedAt(), views, notice);
    }
}
