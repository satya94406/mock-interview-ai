package com.margdarshak.mockinterview.provider;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.margdarshak.mockinterview.domain.Difficulty;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class MockQuestionProviderTest {

    private final MockQuestionProvider provider = new MockQuestionProvider(new ObjectMapper());

    @Test
    void balancesQuestionsAcrossSelectedTopics() {
        List<QuestionDto> picked = provider.findQuestions(List.of("React", "Java"), null, 4);

        Map<String, Long> perTopic = picked.stream().collect(Collectors.groupingBy(QuestionDto::topic, Collectors.counting()));
        assertEquals(4, picked.size());
        assertEquals(2L, perTopic.get("React"));
        assertEquals(2L, perTopic.get("Java"));
    }

    @Test
    void filtersByDifficultyAndMatchesTopicsCaseInsensitively() {
        List<QuestionDto> picked = provider.findQuestions(List.of("sql"), Difficulty.EASY, 10);

        assertEquals(2, picked.size());
        assertTrue(picked.stream().allMatch(q -> q.difficulty() == Difficulty.EASY && q.topic().equals("SQL")));
    }

    @Test
    void returnsEmptyWhenNothingMatches() {
        assertTrue(provider.findQuestions(List.of("Cobol"), null, 5).isEmpty());
    }

    @Test
    void listsTopicsWithDifficultyCounts() {
        assertTrue(provider.listTopics().stream().anyMatch(t -> t.topic().equals("React") && t.counts().get(Difficulty.HARD) == 1));
    }
}
