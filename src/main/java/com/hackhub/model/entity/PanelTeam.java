package com.hackhub.model.entity;

import jakarta.persistence.*;

@Entity
@Table(
    name = "panel_teams",
    uniqueConstraints = {
        @UniqueConstraint(name = "uk_panel_team", columnNames = {"panel_id", "team_id"})
    }
)
public class PanelTeam {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "panel_id", nullable = false)
    private Panel panel;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "team_id", nullable = false)
    private Team team;

    public PanelTeam() {
    }

    public PanelTeam(Panel panel, Team team) {
        this.panel = panel;
        this.team = team;
    }

    public Long getId() {
        return id;
    }

    public void setId(Long id) {
        this.id = id;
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
}
