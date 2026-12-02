package com.margdarshak.mockinterview.service;

import com.margdarshak.mockinterview.domain.Answer;
import com.margdarshak.mockinterview.domain.AnswerStatus;
import com.margdarshak.mockinterview.domain.Evaluation;
import com.margdarshak.mockinterview.domain.EvaluationStatus;
import com.margdarshak.mockinterview.domain.InterviewSession;
import com.margdarshak.mockinterview.domain.SessionQuestion;
import com.margdarshak.mockinterview.dto.ReportResponse;
import com.margdarshak.mockinterview.dto.ReportResponse.CriterionInfo;
import com.margdarshak.mockinterview.dto.ReportResponse.QuestionReport;
import com.margdarshak.mockinterview.dto.ReportResponse.Scores;
import com.margdarshak.mockinterview.repository.AnswerRepository;
import com.margdarshak.mockinterview.repository.EvaluationRepository;
import com.margdarshak.mockinterview.repository.InterviewSessionRepository;
import com.margdarshak.mockinterview.web.ApiException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.function.ToIntFunction;

@Service
public class ReportService {

    public static final List<CriterionInfo> CRITERIA = List.of(
            new CriterionInfo("accuracy", "Technical accuracy", "Are the facts and concepts in the answer correct?"),
            new CriterionInfo("depth", "Depth", "Does it go beyond definitions: reasoning, trade-offs, examples?"),
            new CriterionInfo("clarity", "Clarity", "Is the answer well structured and easy to follow?"),
            new CriterionInfo("relevance", "Relevance", "Does it directly answer the question that was asked?"),
            new CriterionInfo("communication", "Communication",
                    "Fluency, confidence and professionalism of delivery."));

    private static final Map<String, String> TIPS = Map.of(
            "accuracy", "revisit the fundamentals for the topics where feedback flagged mistakes.",
            "depth", "go beyond definitions: add trade-offs, a concrete example and edge cases.",
            "clarity", "structure answers: state the point first, explain it, then give an example.",
            "relevance", "answer the exact question asked before adding extra context.",
            "communication", "slow down, cut filler words and finish with a one-line summary.");

    private static final double STRONG_THRESHOLD = 7.0;
    private static final double WEAK_THRESHOLD = 6.0;

    private final InterviewSessionRepository sessions;
    private final AnswerRepository answers;
    private final EvaluationRepository evaluations;

    public ReportService(InterviewSessionRepository sessions, AnswerRepository answers,
            EvaluationRepository evaluations) {
        this.sessions = sessions;
        this.answers = answers;
        this.evaluations = evaluations;
    }

    public static Integer overallScore(Collection<Evaluation> all) {
        return all.stream()
                .filter(e -> e.getStatus() == EvaluationStatus.EVALUATED && e.getOverall() != null)
                .mapToInt(Evaluation::getOverall)
                .average()
                .stream().mapToObj(avg -> (int) Math.round(avg))
                .findFirst().orElse(null);
    }

    @Transactional(readOnly = true)
    public ReportResponse buildReport(UUID sessionId) {
        InterviewSession session = sessions.findById(sessionId)
                .orElseThrow(() -> ApiException.notFound("Interview session not found."));
        if (!session.isFinished()) {
            throw ApiException.conflict("The interview is still in progress.");
        }

        Map<UUID, Answer> answerByQuestion = new HashMap<>();
        for (Answer a : answers.findBySessionQuestion_Session_Id(sessionId)) {
            answerByQuestion.put(a.getSessionQuestion().getId(), a);
        }
        Map<UUID, Evaluation> evaluationByAnswer = new HashMap<>();
        for (Evaluation e : evaluations.findByAnswer_SessionQuestion_Session_Id(sessionId)) {
            evaluationByAnswer.put(e.getAnswer().getId(), e);
        }

        List<QuestionReport> items = new ArrayList<>();
        List<Evaluation> scoredEvaluations = new ArrayList<>();
        int answered = 0, skipped = 0, notAttempted = 0, scored = 0, unreliable = 0, failed = 0, pending = 0;

        for (SessionQuestion q : session.getQuestions()) {
            Answer a = answerByQuestion.get(q.getId());
            if (a == null) {
                notAttempted++;
                items.add(item(q, "NOT_ATTEMPTED", null, null));
                continue;
            }
            if (a.getStatus() == AnswerStatus.SKIPPED) {
                skipped++;
                items.add(item(q, "SKIPPED", a, null));
                continue;
            }
            answered++;
            Evaluation e = evaluationByAnswer.get(a.getId());
            if (e == null) {
                pending++;
            } else if (e.getStatus() == EvaluationStatus.EVALUATED) {
                scored++;
                scoredEvaluations.add(e);
            } else if (e.getStatus() == EvaluationStatus.UNRELIABLE) {
                unreliable++;
            } else {
                failed++;
            }
            items.add(item(q, "ANSWERED", a, e));
        }

        Map<String, Double> averages = criteriaAverages(scoredEvaluations);
        List<String> strengths = new ArrayList<>();
        List<String> improvements = new ArrayList<>();
        buildInsights(averages, strengths, improvements);

        Integer overall = overallScore(scoredEvaluations);
        int unscored = failed + pending;
        String summary = summary(session.getQuestions().size(), answered, skipped, notAttempted,
                scored, unreliable, unscored, overall);

        return new ReportResponse(session.getId(), session.getRole(), List.copyOf(session.getTopics()),
                session.getDifficulty(),
                session.getStatus(), session.getCreatedAt(), session.getCompletedAt(),
                unscored == 0, session.getQuestions().size(), answered, skipped, notAttempted,
                scored, unreliable, unscored, overall, summary, averages, strengths, improvements,
                CRITERIA, items);
    }

    private QuestionReport item(SessionQuestion q, String answerStatus, Answer a, Evaluation e) {
        String evaluationStatus = null;
        if ("ANSWERED".equals(answerStatus)) {
            evaluationStatus = e == null ? "PENDING" : e.getStatus().name();
        }
        Scores scores = e == null || e.getStatus() != EvaluationStatus.EVALUATED ? null
                : new Scores(e.getAccuracy(), e.getDepth(), e.getClarity(), e.getRelevance(), e.getCommunication());
        return new QuestionReport(q.getId(), q.getOrderIndex(), q.getText(), q.getCategory(), q.getTopic(),
                q.getDifficulty(), answerStatus,
                a == null ? null : a.getTranscript(),
                a == null ? null : a.getDurationSec(),
                evaluationStatus, scores,
                e == null ? null : e.getOverall(),
                e == null ? null : e.getFeedback(),
                e == null ? null : e.getImprovementTip(),
                e == null ? null : e.getNote(),
                q.getReferencePoints());
    }

    private Map<String, Double> criteriaAverages(List<Evaluation> evals) {
        Map<String, Double> averages = new LinkedHashMap<>();
        if (evals.isEmpty()) {
            return averages;
        }
        averages.put("accuracy", average(evals, Evaluation::getAccuracy));
        averages.put("depth", average(evals, Evaluation::getDepth));
        averages.put("clarity", average(evals, Evaluation::getClarity));
        averages.put("relevance", average(evals, Evaluation::getRelevance));
        averages.put("communication", average(evals, Evaluation::getCommunication));
        return averages;
    }

    private double average(List<Evaluation> evals, ToIntFunction<Evaluation> getter) {
        double avg = evals.stream().mapToInt(getter).average().orElse(0);
        return Math.round(avg * 10.0) / 10.0;
    }

    private void buildInsights(Map<String, Double> averages, List<String> strengths, List<String> improvements) {
        if (averages.isEmpty()) {
            return;
        }
        Map<String, String> labels = new HashMap<>();
        CRITERIA.forEach(c -> labels.put(c.key(), c.label()));

        String weakestKey = null;
        for (Map.Entry<String, Double> entry : averages.entrySet()) {
            String label = labels.get(entry.getKey());
            double value = entry.getValue();
            if (value >= STRONG_THRESHOLD) {
                strengths.add(label + " averaged " + value + "/10 across scored answers.");
            }
            if (value < WEAK_THRESHOLD) {
                improvements.add(label + " averaged " + value + "/10: " + TIPS.get(entry.getKey()));
            }
            if (weakestKey == null || value < averages.get(weakestKey)) {
                weakestKey = entry.getKey();
            }
        }
        if (improvements.isEmpty() && weakestKey != null) {
            improvements.add("Lowest area: " + labels.get(weakestKey) + " (" + averages.get(weakestKey)
                    + "/10). To improve, " + TIPS.get(weakestKey));
        }
        if (strengths.isEmpty()) {
            strengths.add("No criterion reached an average of " + STRONG_THRESHOLD + "/10 yet. Keep practising.");
        }
    }

    private String summary(int total, int answered, int skipped, int notAttempted,
            int scored, int unreliable, int unscored, Integer overall) {
        StringBuilder sb = new StringBuilder();
        sb.append("You were given ").append(total).append(" question(s): ").append(answered).append(" answered, ")
                .append(skipped).append(" skipped, ").append(notAttempted).append(" not reached. ");
        if (overall == null) {
            sb.append("No answer could be scored reliably, so no overall score is shown.");
        } else {
            sb.append("Overall score: ").append(overall).append("/100, based on ").append(scored)
                    .append(" reliably scored answer(s).");
            if (scored < 3) {
                sb.append(" That is very few answers, so treat the score as a rough indication only.");
            }
        }
        if (unreliable > 0) {
            sb.append(' ').append(unreliable)
                    .append(" answer(s) were too short or unclear to score reliably and are excluded.");
        }
        if (unscored > 0) {
            sb.append(' ').append(unscored).append(
                    " answer(s) could not be scored because the evaluation service failed; use Retry evaluation.");
        }
        return sb.toString();
    }
}
