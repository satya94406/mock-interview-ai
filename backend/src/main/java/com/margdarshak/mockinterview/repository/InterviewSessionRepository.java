package com.margdarshak.mockinterview.repository;

import com.margdarshak.mockinterview.domain.InterviewSession;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.UUID;

public interface InterviewSessionRepository extends JpaRepository<InterviewSession, UUID> {

    List<InterviewSession> findTop10ByAnonUserIdOrderByCreatedAtDesc(String anonUserId);
}
