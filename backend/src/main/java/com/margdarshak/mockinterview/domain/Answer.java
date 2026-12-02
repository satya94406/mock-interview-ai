package com.margdarshak.mockinterview.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.OneToOne;
import jakarta.persistence.Table;

import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "answers")
public class Answer {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @OneToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "session_question_id", nullable = false, unique = true)
    private SessionQuestion sessionQuestion;

    @Column(columnDefinition = "TEXT")
    private String transcript;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 10)
    private AnswerStatus status;

    @Column(name = "duration_sec")
    private Integer durationSec;

    @Column(name = "idempotency_key", nullable = false, unique = true, length = 100)
    private String idempotencyKey;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt;

    protected Answer() {
    }

    public Answer(SessionQuestion sessionQuestion, AnswerStatus status, String transcript,
            Integer durationSec, String idempotencyKey) {
        this.sessionQuestion = sessionQuestion;
        this.status = status;
        this.transcript = transcript;
        this.durationSec = durationSec;
        this.idempotencyKey = idempotencyKey;
        this.createdAt = Instant.now();
    }

    public UUID getId() {
        return id;
    }

    public SessionQuestion getSessionQuestion() {
        return sessionQuestion;
    }

    public String getTranscript() {
        return transcript;
    }

    public AnswerStatus getStatus() {
        return status;
    }

    public Integer getDurationSec() {
        return durationSec;
    }

    public String getIdempotencyKey() {
        return idempotencyKey;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }
}
