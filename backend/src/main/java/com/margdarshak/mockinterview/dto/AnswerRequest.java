package com.margdarshak.mockinterview.dto;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.util.UUID;

public record AnswerRequest(
                @NotNull UUID questionId,
                @Size(max = 5000) String transcript,
                @Min(0) @Max(86400) Integer durationSec,
                boolean skipped,
                @NotBlank @Size(max = 100) String idempotencyKey) {
}
