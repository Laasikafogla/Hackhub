package com.hackhub.model.dto;

import java.util.List;

public class LeaderboardEntryDto {

    private Integer overallRank;
    private Integer rankInPanel;
    private Long teamId;
    private String teamName;
    private String projectTitle;
    private String repoUrl;
    private List<String> memberNames;
    private String panelName;
    private String roundName;
    private int roundNumber;
    private Double weightedAvg;
    private String status; // QUALIFIED, ELIMINATED, DISQUALIFIED
    private String disqualifyReason;

    public LeaderboardEntryDto() {
    }

    public Integer getOverallRank() {
        return overallRank;
    }

    public void setOverallRank(Integer overallRank) {
        this.overallRank = overallRank;
    }

    public Integer getRankInPanel() {
        return rankInPanel;
    }

    public void setRankInPanel(Integer rankInPanel) {
        this.rankInPanel = rankInPanel;
    }

    public Long getTeamId() {
        return teamId;
    }

    public void setTeamId(Long teamId) {
        this.teamId = teamId;
    }

    public String getTeamName() {
        return teamName;
    }

    public void setTeamName(String teamName) {
        this.teamName = teamName;
    }

    public String getProjectTitle() {
        return projectTitle;
    }

    public void setProjectTitle(String projectTitle) {
        this.projectTitle = projectTitle;
    }

    public String getRepoUrl() {
        return repoUrl;
    }

    public void setRepoUrl(String repoUrl) {
        this.repoUrl = repoUrl;
    }

    public List<String> getMemberNames() {
        return memberNames;
    }

    public void setMemberNames(List<String> memberNames) {
        this.memberNames = memberNames;
    }

    public String getPanelName() {
        return panelName;
    }

    public void setPanelName(String panelName) {
        this.panelName = panelName;
    }

    public String getRoundName() {
        return roundName;
    }

    public void setRoundName(String roundName) {
        this.roundName = roundName;
    }

    public int getRoundNumber() {
        return roundNumber;
    }

    public void setRoundNumber(int roundNumber) {
        this.roundNumber = roundNumber;
    }

    public Double getWeightedAvg() {
        return weightedAvg;
    }

    public void setWeightedAvg(Double weightedAvg) {
        this.weightedAvg = weightedAvg;
    }

    public String getStatus() {
        return status;
    }

    public void setStatus(String status) {
        this.status = status;
    }

    public String getDisqualifyReason() {
        return disqualifyReason;
    }

    public void setDisqualifyReason(String disqualifyReason) {
        this.disqualifyReason = disqualifyReason;
    }
}
