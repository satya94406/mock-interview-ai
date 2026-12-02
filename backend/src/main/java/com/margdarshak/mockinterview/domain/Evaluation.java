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
@Table(name = "evaluations")
public class Evaluation {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @OneToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "answer_id", nullable = false, unique = true)
    private Answer answer;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 12)
    private EvaluationStatus status;

    private Integer accuracy;
    private Integer depth;
    private Integer clarity;
    private Integer relevance;
    private Integer communication;

    private Integer overall;

    @Column(columnDefinition = "TEXT")
    private String feedback;

    @Column(name = "improvement_tip", columnDefinition = "TEXT")
    private String improvementTip;

    @Column(columnDefinition = "TEXT")
    private String note;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt;

    protected Evaluation() {
    }

    public Evaluation(Answer answer) {
        this.answer = answer;
        this.createdAt = Instant.now();
    }

    public void update(EvaluationStatus status, Integer accuracy, Integer depth, Integer clarity,
            Integer relevance, Integer communication, String feedback,
            String improvementTip, String note) {
        this.status = status;
        this.accuracy = accuracy;
        this.depth = depth;
        this.clarity = clarity;
        this.relevance = relevance;
        this.communication = communication;
        this.feedback = feedback;
        this.improvementTip = improvementTip;
        this.note = note;
        boolean scored = status == EvaluationStatus.EVALUATED
                && accuracy != null && depth != null && clarity != null
                && relevance != null && communication != null;
        this.overall = scored
                ? (int) Math.round((accuracy + depth + clarity + relevance + communication) / 5.0 * 10)
                : null;
    }

    public UUID getId() {
        return id;
    }

    public Answer getAnswer() {
        return answer;
    }

    public EvaluationStatus getStatus() {
        return status;
    }

    public Integer getAccuracy() {
        return accuracy;
    }

    public Integer getDepth() {
        return depth;
    }

    public Integer getClarity() {
        return clarity;
    }

    public Integer getRelevance() {
        return relevance;
    }

    public Integer getCommunication() {
        return communication;
    }

    public Integer getOverall() {
        return overall;
    }

    public String getFeedback() {
        return feedback;
    }

    public String getImprovementTip() {
        return improvementTip;
    }

    public String getNote() {
        return note;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }
}
