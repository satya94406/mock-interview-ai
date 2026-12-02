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
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;

import java.util.UUID;

@Entity
@Table(name = "session_questions")
public class SessionQuestion {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "session_id", nullable = false)
    private InterviewSession session;

    @Column(name = "order_index", nullable = false)
    private int orderIndex;

    @Column(columnDefinition = "TEXT", nullable = false)
    private String text;

    @Column(length = 40)
    private String category;

    @Enumerated(EnumType.STRING)
    @Column(length = 10)
    private Difficulty difficulty;

    @Column(length = 80)
    private String topic;

    @Column(name = "reference_points", columnDefinition = "TEXT")
    private String referencePoints;

    @Column(name = "external_id", length = 80)
    private String externalId;

    protected SessionQuestion() {
    }

    public SessionQuestion(int orderIndex, String text, String category, Difficulty difficulty,
            String topic, String referencePoints, String externalId) {
        this.orderIndex = orderIndex;
        this.text = text;
        this.category = category;
        this.difficulty = difficulty;
        this.topic = topic;
        this.referencePoints = referencePoints;
        this.externalId = externalId;
    }

    void setSession(InterviewSession session) {
        this.session = session;
    }

    public UUID getId() {
        return id;
    }

    public InterviewSession getSession() {
        return session;
    }

    public int getOrderIndex() {
        return orderIndex;
    }

    public String getText() {
        return text;
    }

    public String getCategory() {
        return category;
    }

    public Difficulty getDifficulty() {
        return difficulty;
    }

    public String getTopic() {
        return topic;
    }

    public String getReferencePoints() {
        return referencePoints;
    }

    public String getExternalId() {
        return externalId;
    }
}
