package com.hackhub.service;

import com.hackhub.exception.BusinessRuleViolationException;
import com.hackhub.exception.ResourceNotFoundException;
import com.hackhub.exception.UnauthorizedException;
import com.hackhub.model.dto.LeaderboardDto;
import com.hackhub.model.dto.LeaderboardEntryDto;
import com.hackhub.model.dto.LeaderboardSummaryDto;
import com.hackhub.model.entity.*;
import com.hackhub.model.enums.EventRole;
import com.hackhub.model.enums.EventStatus;
import com.hackhub.model.enums.RoundResultStatus;
import com.hackhub.repository.*;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.*;
import java.util.stream.Collectors;

@Service
public class LeaderboardService {

    private final EventRepository eventRepository;
    private final EventMemberRepository eventMemberRepository;
    private final RoundRepository roundRepository;
    private final RoundResultRepository roundResultRepository;
    private final TeamRepository teamRepository;
    private final TeamMemberRepository teamMemberRepository;

    public LeaderboardService(EventRepository eventRepository,
                              EventMemberRepository eventMemberRepository,
                              RoundRepository roundRepository,
                              RoundResultRepository roundResultRepository,
                              TeamRepository teamRepository,
                              TeamMemberRepository teamMemberRepository) {
        this.eventRepository = eventRepository;
        this.eventMemberRepository = eventMemberRepository;
        this.roundRepository = roundRepository;
        this.roundResultRepository = roundResultRepository;
        this.teamRepository = teamRepository;
        this.teamMemberRepository = teamMemberRepository;
    }

    @Transactional(readOnly = true)
    public LeaderboardDto getLeaderboard(Long eventId, Long currentUserId) {
        Event event = eventRepository.findById(eventId)
                .orElseThrow(() -> new ResourceNotFoundException("Event not found with id: " + eventId));

        // Visibility rules
        if (event.getStatus() == EventStatus.DRAFT || event.getStatus() == EventStatus.REGISTRATION_OPEN) {
            throw new BusinessRuleViolationException("Leaderboard is not available until judging starts");
        }

        if (event.getStatus() == EventStatus.JUDGING) {
            if (currentUserId == null) {
                throw new UnauthorizedException("Live leaderboard is restricted to the event organizer during judging");
            }
            EventMember member = eventMemberRepository.findByEventIdAndUserId(eventId, currentUserId)
                    .orElseThrow(() -> new UnauthorizedException("Only the event organizer can view the live leaderboard during judging"));
            if (member.getRole() != EventRole.ORGANIZER) {
                throw new UnauthorizedException("Only the event organizer can view the live leaderboard during judging");
            }
        }
        // If event.getStatus() == EventStatus.COMPLETED, it is public to everyone.

        LeaderboardDto dto = new LeaderboardDto();
        dto.setEventId(event.getId());
        dto.setEventTitle(event.getTitle());
        dto.setEventStatus(event.getStatus().name());

        List<Round> rounds = roundRepository.findByEventIdOrderByNumberAsc(eventId);
        List<Team> allTeams = teamRepository.findByEventIdOrderByCreatedAtAsc(eventId);

        if (rounds.isEmpty() || allTeams.isEmpty()) {
            LeaderboardSummaryDto emptySummary = new LeaderboardSummaryDto(allTeams.size(), rounds.size(), 0, null, 0.0, 0.0);
            dto.setSummary(emptySummary);
            dto.setPodium(Collections.emptyList());
            dto.setFinalRankings(Collections.emptyList());
            dto.setEarlierEliminations(Collections.emptyList());
            dto.setChartLabels(Collections.emptyList());
            dto.setChartScores(Collections.emptyList());
            return dto;
        }

        // Identify the latest round with results (or final round)
        Round finalRound = rounds.get(rounds.size() - 1);
        List<RoundResult> finalResults = roundResultRepository.findByRoundIdOrderByRankInPanelAsc(finalRound.getId());

        // In case final round hasn't closed yet during judging, check previous closed rounds
        Round activeOrLatestRoundWithResults = finalRound;
        if (finalResults.isEmpty() && rounds.size() > 1) {
            for (int i = rounds.size() - 1; i >= 0; i--) {
                List<RoundResult> rResults = roundResultRepository.findByRoundIdOrderByRankInPanelAsc(rounds.get(i).getId());
                if (!rResults.isEmpty()) {
                    activeOrLatestRoundWithResults = rounds.get(i);
                    finalResults = rResults;
                    break;
                }
            }
        }

        List<LeaderboardEntryDto> finalRankedEntries = new ArrayList<>();
        List<LeaderboardEntryDto> podium = new ArrayList<>();
        List<String> chartLabels = new ArrayList<>();
        List<Double> chartScores = new ArrayList<>();

        double highestScore = 0.0;
        double sumScore = 0.0;
        int scoredCount = 0;
        int rank = 1;

        // Non-disqualified teams in latest results sorted by weightedAvg desc
        List<RoundResult> validResults = finalResults.stream()
                .filter(r -> r.getStatus() != RoundResultStatus.DISQUALIFIED && !r.getTeam().isDisqualified())
                .sorted(Comparator.comparing((RoundResult r) -> r.getWeightedAvg() != null ? r.getWeightedAvg() : 0.0).reversed()
                        .thenComparing(r -> r.getTeam().getCreatedAt()))
                .collect(Collectors.toList());

        for (RoundResult res : validResults) {
            LeaderboardEntryDto entry = mapToEntry(res, rank);
            finalRankedEntries.add(entry);

            if (res.getWeightedAvg() != null) {
                double score = res.getWeightedAvg();
                if (score > highestScore) {
                    highestScore = score;
                }
                sumScore += score;
                scoredCount++;
                chartLabels.add(res.getTeam().getName());
                chartScores.add(score);
            }

            if (rank <= 3) {
                podium.add(entry);
            }
            rank++;
        }

        // Add disqualified teams in the final round to the table with status badge
        List<RoundResult> disqResults = finalResults.stream()
                .filter(r -> r.getStatus() == RoundResultStatus.DISQUALIFIED || r.getTeam().isDisqualified())
                .collect(Collectors.toList());
        for (RoundResult res : disqResults) {
            LeaderboardEntryDto entry = mapToEntry(res, null);
            entry.setStatus(RoundResultStatus.DISQUALIFIED.name());
            entry.setDisqualifyReason(res.getTeam().getDisqualifyReason());
            finalRankedEntries.add(entry);
        }

        // Gather eliminated teams from earlier rounds
        List<LeaderboardEntryDto> earlierEliminations = new ArrayList<>();
        Set<Long> finalTeamIds = finalResults.stream().map(r -> r.getTeam().getId()).collect(Collectors.toSet());

        for (int i = rounds.size() - 1; i >= 0; i--) {
            Round r = rounds.get(i);
            if (r.getId().equals(activeOrLatestRoundWithResults.getId())) {
                continue;
            }
            List<RoundResult> rResults = roundResultRepository.findByRoundIdOrderByRankInPanelAsc(r.getId());
            for (RoundResult res : rResults) {
                if (!finalTeamIds.contains(res.getTeam().getId())) {
                    LeaderboardEntryDto entry = mapToEntry(res, res.getRankInPanel());
                    earlierEliminations.add(entry);
                    finalTeamIds.add(res.getTeam().getId());
                }
            }
        }

        int disqualifiedCount = (int) allTeams.stream().filter(Team::isDisqualified).count();
        double avgScore = scoredCount > 0 ? (sumScore / scoredCount) : 0.0;
        BigDecimal avgBd = BigDecimal.valueOf(avgScore).setScale(2, RoundingMode.HALF_UP);

        LeaderboardSummaryDto summary = new LeaderboardSummaryDto(
                allTeams.size(),
                rounds.size(),
                disqualifiedCount,
                podium.isEmpty() ? null : podium.get(0).getTeamName(),
                highestScore,
                avgBd.doubleValue()
        );

        dto.setWinner(podium.isEmpty() ? null : podium.get(0));
        dto.setPodium(podium);
        dto.setFinalRankings(finalRankedEntries);
        dto.setEarlierEliminations(earlierEliminations);
        dto.setSummary(summary);
        dto.setChartLabels(chartLabels);
        dto.setChartScores(chartScores);

        return dto;
    }

    private LeaderboardEntryDto mapToEntry(RoundResult res, Integer overallRank) {
        LeaderboardEntryDto entry = new LeaderboardEntryDto();
        entry.setOverallRank(overallRank);
        entry.setRankInPanel(res.getRankInPanel());
        entry.setTeamId(res.getTeam().getId());
        entry.setTeamName(res.getTeam().getName());
        entry.setProjectTitle(res.getTeam().getProjectTitle());
        entry.setRepoUrl(res.getTeam().getRepoUrl());
        entry.setPanelName(res.getPanel() != null ? res.getPanel().getName() : "-");
        entry.setRoundName(res.getRound().getName());
        entry.setRoundNumber(res.getRound().getNumber());
        entry.setWeightedAvg(res.getWeightedAvg());
        entry.setStatus(res.getStatus().name());
        entry.setDisqualifyReason(res.getTeam().getDisqualifyReason());

        List<TeamMember> members = teamMemberRepository.findByTeamId(res.getTeam().getId());
        entry.setMemberNames(members.stream().map(TeamMember::getName).collect(Collectors.toList()));
        return entry;
    }
}
