package com.margdarshak.mockinterview.provider;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.margdarshak.mockinterview.domain.Difficulty;
import com.margdarshak.mockinterview.dto.TopicInfo;
import org.springframework.core.io.ClassPathResource;
import org.springframework.stereotype.Component;

import java.io.IOException;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.EnumMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

@Component
public class MockQuestionProvider implements QuestionProvider {

    private final List<QuestionDto> all;

    public MockQuestionProvider(ObjectMapper mapper) {
        try (InputStream in = new ClassPathResource("questions.json").getInputStream()) {
            this.all = List.copyOf(mapper.readValue(in, new TypeReference<List<QuestionDto>>() {
            }));
        } catch (IOException e) {
            throw new IllegalStateException("Could not load questions.json", e);
        }
    }

    @Override
    public List<QuestionDto> findQuestions(Collection<String> topics, Difficulty difficulty, int limit) {
        Set<String> wanted = topics == null ? Set.of()
                : topics.stream()
                        .map(t -> t.toLowerCase(Locale.ROOT))
                        .collect(Collectors.toSet());

        Map<String, List<QuestionDto>> byTopic = new LinkedHashMap<>();
        for (QuestionDto q : all) {
            boolean topicMatches = wanted.isEmpty()
                    || wanted.contains(q.topic().toLowerCase(Locale.ROOT))
                    || wanted.contains(q.category().toLowerCase(Locale.ROOT));
            boolean difficultyMatches = difficulty == null || q.difficulty() == difficulty;
            if (topicMatches && difficultyMatches) {
                byTopic.computeIfAbsent(q.topic(), k -> new ArrayList<>()).add(q);
            }
        }
        byTopic.values().forEach(Collections::shuffle);

        List<QuestionDto> picked = new ArrayList<>();
        boolean tookAny = true;
        while (picked.size() < limit && tookAny) {
            tookAny = false;
            for (List<QuestionDto> bucket : byTopic.values()) {
                if (!bucket.isEmpty() && picked.size() < limit) {
                    picked.add(bucket.remove(0));
                    tookAny = true;
                }
            }
        }
        return picked;
    }

    @Override
    public List<TopicInfo> listTopics() {
        Map<String, String> categoryByTopic = new LinkedHashMap<>();
        Map<String, Map<Difficulty, Integer>> counts = new LinkedHashMap<>();
        for (QuestionDto q : all) {
            categoryByTopic.putIfAbsent(q.topic(), q.category());
            counts.computeIfAbsent(q.topic(), k -> new EnumMap<>(Difficulty.class))
                    .merge(q.difficulty(), 1, Integer::sum);
        }
        List<TopicInfo> result = new ArrayList<>();
        counts.forEach((topic, c) -> result.add(new TopicInfo(topic, categoryByTopic.get(topic), c)));
        return result;
    }
}
