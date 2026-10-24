package com.hackhub.model.dto;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.PositiveOrZero;

public class ScoreSubmitDto {

    @NotNull(message = "Team ID is required")
    private Long teamId;

    @NotNull(message = "Criterion ID is required")
    private Long criterionId;

    @NotNull(message = "Score value is required")
    @PositiveOrZero(message = "Score value cannot be negative")
    private Double value;

    private String comment;

    public ScoreSubmitDto() {
    }

    public ScoreSubmitDto(Long teamId, Long criterionId, Double value, String comment) {
        this.teamId = teamId;
        this.criterionId = criterionId;
        this.value = value;
        this.comment = comment;
    }

    public Long getTeamId() {
        return teamId;
    }

    public void setTeamId(Long teamId) {
        this.teamId = teamId;
    }

    public Long getCriterionId() {
        return criterionId;
    }

    public void setCriterionId(Long criterionId) {
        this.criterionId = criterionId;
    }

    public Double getValue() {
        return value;
    }

    public void setValue(Double value) {
        this.value = value;
    }

    public String getComment() {
        return comment;
    }

    public void setComment(String comment) {
        this.comment = comment;
    }
}
