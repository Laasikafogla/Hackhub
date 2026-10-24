package com.hackhub.model.entity;

import jakarta.persistence.*;
import java.time.LocalDateTime;

@Entity
@Table(
    name = "scores",
    uniqueConstraints = {
        @UniqueConstraint(name = "uk_score_judge_team_criterion", columnNames = {"judge_member_id", "team_id", "criterion_id"})
    }
)
public class Score {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "round_id", nullable = false)
    private Round round;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "panel_id", nullable = false)
    private Panel panel;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "judge_member_id", nullable = false)
    private EventMember judgeMember;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "team_id", nullable = false)
    private Team team;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "criterion_id", nullable = false)
    private Criterion criterion;

    @Column(name = "score_value", nullable = false)
    private double value;

    @Column(columnDefinition = "TEXT")
    private String comment;

    @Column(name = "updated_at", nullable = false)
    private LocalDateTime updatedAt;

    public Score() {
    }

    public Score(Round round, Panel panel, EventMember judgeMember, Team team, Criterion criterion, double value, String comment) {
        this.round = round;
        this.panel = panel;
        this.judgeMember = judgeMember;
        this.team = team;
        this.criterion = criterion;
        this.value = value;
        this.comment = comment;
        this.updatedAt = LocalDateTime.now();
    }

    @PrePersist
    @PreUpdate
    public void preUpdate() {
        this.updatedAt = LocalDateTime.now();
    }

    public Long getId() {
        return id;
    }

    public void setId(Long id) {
        this.id = id;
    }

    public Round getRound() {
        return round;
    }

    public void setRound(Round round) {
        this.round = round;
    }

    public Panel getPanel() {
        return panel;
    }

    public void setPanel(Panel panel) {
        this.panel = panel;
    }

    public EventMember getJudgeMember() {
        return judgeMember;
    }

    public void setJudgeMember(EventMember judgeMember) {
        this.judgeMember = judgeMember;
    }

    public Team getTeam() {
        return team;
    }

    public void setTeam(Team team) {
        this.team = team;
    }

    public Criterion getCriterion() {
        return criterion;
    }

    public void setCriterion(Criterion criterion) {
        this.criterion = criterion;
    }

    public double getValue() {
        return value;
    }

    public void setValue(double value) {
        this.value = value;
    }

    public String getComment() {
        return comment;
    }

    public void setComment(String comment) {
        this.comment = comment;
    }

    public LocalDateTime getUpdatedAt() {
        return updatedAt;
    }

    public void setUpdatedAt(LocalDateTime updatedAt) {
        this.updatedAt = updatedAt;
    }
}
