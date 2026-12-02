package com.margdarshak.mockinterview.dto;

import com.margdarshak.mockinterview.domain.Difficulty;

import java.util.Map;

public record TopicInfo(String topic, String category, Map<Difficulty, Integer> counts) {
}
