package com.hackhub.model.entity;

import com.hackhub.model.enums.RoundStatus;
import jakarta.persistence.*;
import java.util.ArrayList;
import java.util.List;

@Entity
@Table(
    name = "rounds",
    uniqueConstraints = {
        @UniqueConstraint(name = "uk_event_round_number", columnNames = {"event_id", "round_number"})
    }
)
public class Round {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "event_id", nullable = false)
    private Event event;

    @Column(name = "round_number", nullable = false)
    private int number;

    @Column(nullable = false)
    private String name;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private RoundStatus status = RoundStatus.DRAFT;

    @Column(name = "advance_per_panel")
    private Integer advancePerPanel;

    @OneToMany(mappedBy = "round", cascade = CascadeType.ALL, orphanRemoval = true)
    private List<Criterion> criteria = new ArrayList<>();

    @OneToMany(mappedBy = "round", cascade = CascadeType.ALL, orphanRemoval = true)
    private List<Panel> panels = new ArrayList<>();

    public Round() {
    }

    public Round(Event event, int number, String name, Integer advancePerPanel) {
        this.event = event;
        this.number = number;
        this.name = name;
        this.advancePerPanel = advancePerPanel;
        this.status = RoundStatus.DRAFT;
    }

    public Long getId() {
        return id;
    }

    public void setId(Long id) {
        this.id = id;
    }

    public Event getEvent() {
        return event;
    }

    public void setEvent(Event event) {
        this.event = event;
    }

    public int getNumber() {
        return number;
    }

    public void setNumber(int number) {
        this.number = number;
    }

    public String getName() {
        return name;
    }

    public void setName(String name) {
        this.name = name;
    }

    public RoundStatus getStatus() {
        return status;
    }

    public void setStatus(RoundStatus status) {
        this.status = status;
    }

    public Integer getAdvancePerPanel() {
        return advancePerPanel;
    }

    public void setAdvancePerPanel(Integer advancePerPanel) {
        this.advancePerPanel = advancePerPanel;
    }

    public List<Criterion> getCriteria() {
        return criteria;
    }

    public void setCriteria(List<Criterion> criteria) {
        this.criteria = criteria;
    }

    public List<Panel> getPanels() {
        return panels;
    }

    public void setPanels(List<Panel> panels) {
        this.panels = panels;
    }
}
