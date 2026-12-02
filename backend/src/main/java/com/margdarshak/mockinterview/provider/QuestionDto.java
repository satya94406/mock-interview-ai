package com.margdarshak.mockinterview.provider;

import com.margdarshak.mockinterview.domain.Difficulty;

public record QuestionDto(
                String id,
                String text,
                String category,
                Difficulty difficulty,
                String topic,
                String referencePoints) {
}
