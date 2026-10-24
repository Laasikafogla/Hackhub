package com.hackhub.model.entity;

import jakarta.persistence.*;
import java.util.ArrayList;
import java.util.List;

@Entity
@Table(name = "panels")
public class Panel {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "round_id", nullable = false)
    private Round round;

    @Column(nullable = false)
    private String name;

    @OneToMany(mappedBy = "panel", cascade = CascadeType.ALL, orphanRemoval = true)
    private List<PanelJudge> panelJudges = new ArrayList<>();

    @OneToMany(mappedBy = "panel", cascade = CascadeType.ALL, orphanRemoval = true)
    private List<PanelTeam> panelTeams = new ArrayList<>();

    public Panel() {
    }

    public Panel(Round round, String name) {
        this.round = round;
        this.name = name;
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

    public String getName() {
        return name;
    }

    public void setName(String name) {
        this.name = name;
    }

    public List<PanelJudge> getPanelJudges() {
        return panelJudges;
    }

    public void setPanelJudges(List<PanelJudge> panelJudges) {
        this.panelJudges = panelJudges;
    }

    public List<PanelTeam> getPanelTeams() {
        return panelTeams;
    }

    public void setPanelTeams(List<PanelTeam> panelTeams) {
        this.panelTeams = panelTeams;
    }
}
