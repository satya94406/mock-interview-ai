package com.margdarshak.mockinterview.provider;

import com.margdarshak.mockinterview.domain.Difficulty;
import com.margdarshak.mockinterview.dto.TopicInfo;

import java.util.Collection;
import java.util.List;

public interface QuestionProvider {

    List<QuestionDto> findQuestions(Collection<String> topics, Difficulty difficulty, int limit);

    List<TopicInfo> listTopics();
}
