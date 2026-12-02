package com.margdarshak.mockinterview.dto;

import com.margdarshak.mockinterview.domain.Difficulty;
import com.margdarshak.mockinterview.domain.SessionStatus;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

public record SessionResponse(
                UUID id,
                String role,
                List<String> topics,
                Difficulty difficulty,
                int questionCount,
                SessionStatus status,
                int currentIndex,
                Instant createdAt,
                Instant completedAt,
                List<QuestionView> questions,
                String notice) {

        public record QuestionView(
                        UUID id,
                        int orderIndex,
                        String text,
                        String category,
                        Difficulty difficulty,
                        String topic,
                        String answerStatus,
                        String transcript) {
        }
}
