package com.margdarshak.mockinterview.repository;

import com.margdarshak.mockinterview.domain.Evaluation;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface EvaluationRepository extends JpaRepository<Evaluation, UUID> {

    Optional<Evaluation> findByAnswer_Id(UUID answerId);

    List<Evaluation> findByAnswer_SessionQuestion_Session_Id(UUID sessionId);
}
