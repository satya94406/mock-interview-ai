package com.margdarshak.mockinterview.dto;

import com.margdarshak.mockinterview.domain.Difficulty;
import com.margdarshak.mockinterview.domain.SessionStatus;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

public record SessionSummary(
        UUID id,
        String role,
        List<String> topics,
        Difficulty difficulty,
        SessionStatus status,
        int questionCount,
        Instant createdAt,
        Integer overallScore) {
}
