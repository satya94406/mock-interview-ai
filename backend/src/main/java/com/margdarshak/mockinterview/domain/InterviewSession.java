package com.margdarshak.mockinterview.domain;

import jakarta.persistence.CascadeType;
import jakarta.persistence.CollectionTable;
import jakarta.persistence.Column;
import jakarta.persistence.ElementCollection;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.OneToMany;
import jakarta.persistence.OrderBy;
import jakarta.persistence.Table;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

@Entity
@Table(name = "interview_sessions")
public class InterviewSession {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @Column(name = "anon_user_id", nullable = false, length = 64)
    private String anonUserId;

    @Column(length = 120)
    private String role;

    @ElementCollection(fetch = FetchType.EAGER)
    @CollectionTable(name = "interview_session_topics", joinColumns = @JoinColumn(name = "session_id"))
    @Column(name = "topic", length = 80)
    private List<String> topics = new ArrayList<>();

    @Enumerated(EnumType.STRING)
    @Column(length = 10)
    private Difficulty difficulty;

    @Column(name = "question_count", nullable = false)
    private int questionCount;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private SessionStatus status;

    @Column(name = "current_index", nullable = false)
    private int currentIndex;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt;

    @Column(name = "completed_at")
    private Instant completedAt;

    @Column(name = "evaluated_at")
    private Instant evaluatedAt;

    @Column(name = "overall_score")
    private Integer overallScore;

    @OneToMany(mappedBy = "session", cascade = CascadeType.ALL, orphanRemoval = true)
    @OrderBy("orderIndex ASC")
    private List<SessionQuestion> questions = new ArrayList<>();

    protected InterviewSession() {
    }

    public InterviewSession(String anonUserId, String role, List<String> topics, Difficulty difficulty) {
        this.anonUserId = anonUserId;
        this.role = role;
        this.topics = new ArrayList<>(topics);
        this.difficulty = difficulty;
        this.status = SessionStatus.CREATED;
        this.createdAt = Instant.now();
    }

    public void addQuestion(SessionQuestion question) {
        question.setSession(this);
        questions.add(question);
        questionCount = questions.size();
    }

    public boolean isFinished() {
        return status == SessionStatus.COMPLETED || status == SessionStatus.ENDED_EARLY;
    }

    public UUID getId() {
        return id;
    }

    public String getAnonUserId() {
        return anonUserId;
    }

    public String getRole() {
        return role;
    }

    public List<String> getTopics() {
        return topics;
    }

    public Difficulty getDifficulty() {
        return difficulty;
    }

    public int getQuestionCount() {
        return questionCount;
    }

    public SessionStatus getStatus() {
        return status;
    }

    public int getCurrentIndex() {
        return currentIndex;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }

    public Instant getCompletedAt() {
        return completedAt;
    }

    public Instant getEvaluatedAt() {
        return evaluatedAt;
    }

    public Integer getOverallScore() {
        return overallScore;
    }

    public List<SessionQuestion> getQuestions() {
        return questions;
    }

    public void setStatus(SessionStatus status) {
        this.status = status;
    }

    public void setCurrentIndex(int currentIndex) {
        this.currentIndex = currentIndex;
    }

    public void setCompletedAt(Instant completedAt) {
        this.completedAt = completedAt;
    }

    public void setEvaluatedAt(Instant evaluatedAt) {
        this.evaluatedAt = evaluatedAt;
    }

    public void setOverallScore(Integer overallScore) {
        this.overallScore = overallScore;
    }
}
