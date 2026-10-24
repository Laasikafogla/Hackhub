package com.hackhub.model.dto;

public class LeaderboardSummaryDto {

    private int totalTeams;
    private int totalRounds;
    private int disqualifiedCount;
    private String winnerName;
    private Double highestScore;
    private Double averageScore;

    public LeaderboardSummaryDto() {
    }

    public LeaderboardSummaryDto(int totalTeams, int totalRounds, int disqualifiedCount, String winnerName, Double highestScore, Double averageScore) {
        this.totalTeams = totalTeams;
        this.totalRounds = totalRounds;
        this.disqualifiedCount = disqualifiedCount;
        this.winnerName = winnerName;
        this.highestScore = highestScore;
        this.averageScore = averageScore;
    }

    public int getTotalTeams() {
        return totalTeams;
    }

    public void setTotalTeams(int totalTeams) {
        this.totalTeams = totalTeams;
    }

    public int getTotalRounds() {
        return totalRounds;
    }

    public void setTotalRounds(int totalRounds) {
        this.totalRounds = totalRounds;
    }

    public int getDisqualifiedCount() {
        return disqualifiedCount;
    }

    public void setDisqualifiedCount(int disqualifiedCount) {
        this.disqualifiedCount = disqualifiedCount;
    }

    public String getWinnerName() {
        return winnerName;
    }

    public void setWinnerName(String winnerName) {
        this.winnerName = winnerName;
    }

    public Double getHighestScore() {
        return highestScore;
    }

    public void setHighestScore(Double highestScore) {
        this.highestScore = highestScore;
    }

    public Double getAverageScore() {
        return averageScore;
    }

    public void setAverageScore(Double averageScore) {
        this.averageScore = averageScore;
    }
}
