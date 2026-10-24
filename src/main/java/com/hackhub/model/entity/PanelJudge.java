package com.hackhub.model.entity;

import jakarta.persistence.*;

@Entity
@Table(
    name = "panel_judges",
    uniqueConstraints = {
        @UniqueConstraint(name = "uk_panel_judge", columnNames = {"panel_id", "judge_member_id"})
    }
)
public class PanelJudge {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "panel_id", nullable = false)
    private Panel panel;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "judge_member_id", nullable = false)
    private EventMember judgeMember;

    public PanelJudge() {
    }

    public PanelJudge(Panel panel, EventMember judgeMember) {
        this.panel = panel;
        this.judgeMember = judgeMember;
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

    public EventMember getJudgeMember() {
        return judgeMember;
    }

    public void setJudgeMember(EventMember judgeMember) {
        this.judgeMember = judgeMember;
    }
}
