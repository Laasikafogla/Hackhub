package com.hackhub.model.dto;

import java.util.List;

public class LeaderboardDto {

    private Long eventId;
    private String eventTitle;
    private String eventStatus;
    private LeaderboardEntryDto winner;
    private List<LeaderboardEntryDto> podium;
    private List<LeaderboardEntryDto> finalRankings;
    private List<LeaderboardEntryDto> earlierEliminations;
    private LeaderboardSummaryDto summary;
    private List<String> chartLabels;
    private List<Double> chartScores;

    public LeaderboardDto() {
    }

    public Long getEventId() {
        return eventId;
    }

    public void setEventId(Long eventId) {
        this.eventId = eventId;
    }

    public String getEventTitle() {
        return eventTitle;
    }

    public void setEventTitle(String eventTitle) {
        this.eventTitle = eventTitle;
    }

    public String getEventStatus() {
        return eventStatus;
    }

    public void setEventStatus(String eventStatus) {
        this.eventStatus = eventStatus;
    }

    public LeaderboardEntryDto getWinner() {
        return winner;
    }

    public void setWinner(LeaderboardEntryDto winner) {
        this.winner = winner;
    }

    public List<LeaderboardEntryDto> getPodium() {
        return podium;
    }

    public void setPodium(List<LeaderboardEntryDto> podium) {
        this.podium = podium;
    }

    public List<LeaderboardEntryDto> getFinalRankings() {
        return finalRankings;
    }

    public void setFinalRankings(List<LeaderboardEntryDto> finalRankings) {
        this.finalRankings = finalRankings;
    }

    public List<LeaderboardEntryDto> getEarlierEliminations() {
        return earlierEliminations;
    }

    public void setEarlierEliminations(List<LeaderboardEntryDto> earlierEliminations) {
        this.earlierEliminations = earlierEliminations;
    }

    public LeaderboardSummaryDto getSummary() {
        return summary;
    }

    public void setSummary(LeaderboardSummaryDto summary) {
        this.summary = summary;
    }

    public List<String> getChartLabels() {
        return chartLabels;
    }

    public void setChartLabels(List<String> chartLabels) {
        this.chartLabels = chartLabels;
    }

    public List<Double> getChartScores() {
        return chartScores;
    }

    public void setChartScores(List<Double> chartScores) {
        this.chartScores = chartScores;
    }
}
