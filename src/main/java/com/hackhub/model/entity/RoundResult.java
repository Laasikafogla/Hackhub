package com.hackhub.model.entity;

import com.hackhub.model.enums.RoundResultStatus;
import jakarta.persistence.*;

@Entity
@Table(
    name = "round_results",
    uniqueConstraints = {
        @UniqueConstraint(name = "uk_round_team", columnNames = {"round_id", "team_id"})
    }
)
public class RoundResult {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "round_id", nullable = false)
    private Round round;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "panel_id")
    private Panel panel;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "team_id", nullable = false)
    private Team team;

    @Column(name = "weighted_avg")
    private Double weightedAvg;

    @Column(name = "rank_in_panel")
    private Integer rankInPanel;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private RoundResultStatus status;

    @Column(columnDefinition = "TEXT")
    private String reason;

    public RoundResult() {
    }

    public RoundResult(Round round, Panel panel, Team team, Double weightedAvg, Integer rankInPanel, RoundResultStatus status, String reason) {
        this.round = round;
        this.panel = panel;
        this.team = team;
        this.weightedAvg = weightedAvg;
        this.rankInPanel = rankInPanel;
        this.status = status;
        this.reason = reason;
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

    public Team getTeam() {
        return team;
    }

    public void setTeam(Team team) {
        this.team = team;
    }

    public Double getWeightedAvg() {
        return weightedAvg;
    }

    public void setWeightedAvg(Double weightedAvg) {
        this.weightedAvg = weightedAvg;
    }

    public Integer getRankInPanel() {
        return rankInPanel;
    }

    public void setRankInPanel(Integer rankInPanel) {
        this.rankInPanel = rankInPanel;
    }

    public RoundResultStatus getStatus() {
        return status;
    }

    public void setStatus(RoundResultStatus status) {
        this.status = status;
    }

    public String getReason() {
        return reason;
    }

    public void setReason(String reason) {
        this.reason = reason;
    }
}
