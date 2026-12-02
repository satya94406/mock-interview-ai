package com.margdarshak.mockinterview.dto;

import com.margdarshak.mockinterview.domain.Difficulty;
import com.margdarshak.mockinterview.domain.SessionStatus;

import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.UUID;

public record ReportResponse(
                UUID sessionId,
                String role,
                List<String> topics,
                Difficulty difficulty,
                SessionStatus status,
                Instant createdAt,
                Instant completedAt,
                boolean evaluationComplete,
                int totalQuestions,
                int answeredCount,
                int skippedCount,
                int notAttemptedCount,
                int scoredCount,
                int unreliableCount,
                int failedCount,
                Integer overallScore,
                String summary,
                Map<String, Double> criteriaAverages,
                List<String> strengths,
                List<String> improvements,
                List<CriterionInfo> criteria,
                List<QuestionReport> items) {

        public record CriterionInfo(String key, String label, String description) {
        }

        public record Scores(Integer accuracy, Integer depth, Integer clarity, Integer relevance,
                        Integer communication) {
        }

        public record QuestionReport(
                        UUID questionId,
                        int orderIndex,
                        String text,
                        String category,
                        String topic,
                        Difficulty difficulty,
                        String answerStatus,
                        String transcript,
                        Integer durationSec,
                        String evaluationStatus,
                        Scores scores,
                        Integer overall,
                        String feedback,
                        String improvementTip,
                        String note,
                        String referencePoints) {
        }
}
