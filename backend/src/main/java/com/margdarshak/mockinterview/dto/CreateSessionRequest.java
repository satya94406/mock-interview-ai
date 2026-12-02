package com.margdarshak.mockinterview.dto;

import com.margdarshak.mockinterview.domain.Difficulty;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.Size;

import java.util.List;

public record CreateSessionRequest(
        @Size(max = 120) String role,
        @NotEmpty @Size(max = 10) List<@NotBlank @Size(max = 80) String> topics,
        Difficulty difficulty,
        @Min(1) @Max(15) Integer questionCount) {
}
