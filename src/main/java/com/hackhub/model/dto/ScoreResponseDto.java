package com.hackhub.model.dto;

public class ScoreResponseDto {

    private boolean success;
    private Long scoreId;
    private Long teamId;
    private Long criterionId;
    private Double value;
    private String comment;
    private Double teamWeightedTotal;
    private String message;

    public ScoreResponseDto() {
    }

    public ScoreResponseDto(boolean success, Long scoreId, Long teamId, Long criterionId, Double value, String comment, Double teamWeightedTotal, String message) {
        this.success = success;
        this.scoreId = scoreId;
        this.teamId = teamId;
        this.criterionId = criterionId;
        this.value = value;
        this.comment = comment;
        this.teamWeightedTotal = teamWeightedTotal;
        this.message = message;
    }

    public boolean isSuccess() {
        return success;
    }

    public void setSuccess(boolean success) {
        this.success = success;
    }

    public Long getScoreId() {
        return scoreId;
    }

    public void setScoreId(Long scoreId) {
        this.scoreId = scoreId;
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

    public Double getTeamWeightedTotal() {
        return teamWeightedTotal;
    }

    public void setTeamWeightedTotal(Double teamWeightedTotal) {
        this.teamWeightedTotal = teamWeightedTotal;
    }

    public String getMessage() {
        return message;
    }

    public void setMessage(String message) {
        this.message = message;
    }
}
