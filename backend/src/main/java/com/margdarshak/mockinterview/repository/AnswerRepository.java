package com.margdarshak.mockinterview.repository;

import com.margdarshak.mockinterview.domain.Answer;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface AnswerRepository extends JpaRepository<Answer, UUID> {

    Optional<Answer> findByIdempotencyKey(String idempotencyKey);

    Optional<Answer> findBySessionQuestion_Id(UUID sessionQuestionId);

    List<Answer> findBySessionQuestion_Session_Id(UUID sessionId);
}
