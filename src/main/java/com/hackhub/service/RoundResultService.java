package com.hackhub.service;

import com.hackhub.exception.BusinessRuleViolationException;
import com.hackhub.exception.ResourceNotFoundException;
import com.hackhub.exception.UnauthorizedException;
import com.hackhub.model.entity.*;
import com.hackhub.model.enums.EventRole;
import com.hackhub.model.enums.EventStatus;
import com.hackhub.model.enums.RoundResultStatus;
import com.hackhub.model.enums.RoundStatus;
import com.hackhub.repository.*;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.*;
import java.util.stream.Collectors;

@Service
public class RoundResultService {

    private final RoundRepository roundRepository;
    private final PanelRepository panelRepository;
    private final PanelJudgeRepository panelJudgeRepository;
    private final PanelTeamRepository panelTeamRepository;
    private final CriterionRepository criterionRepository;
    private final ScoreRepository scoreRepository;
    private final RoundResultRepository roundResultRepository;
    private final EventMemberRepository eventMemberRepository;

    public RoundResultService(RoundRepository roundRepository,
                              PanelRepository panelRepository,
                              PanelJudgeRepository panelJudgeRepository,
                              PanelTeamRepository panelTeamRepository,
                              CriterionRepository criterionRepository,
                              ScoreRepository scoreRepository,
                              RoundResultRepository roundResultRepository,
                              EventMemberRepository eventMemberRepository) {
        this.roundRepository = roundRepository;
        this.panelRepository = panelRepository;
        this.panelJudgeRepository = panelJudgeRepository;
        this.panelTeamRepository = panelTeamRepository;
        this.criterionRepository = criterionRepository;
        this.scoreRepository = scoreRepository;
        this.roundResultRepository = roundResultRepository;
        this.eventMemberRepository = eventMemberRepository;
    }

    private void verifyOrganizer(Long eventId, Long currentUserId) {
        EventMember member = eventMemberRepository.findByEventIdAndUserId(eventId, currentUserId)
                .orElseThrow(() -> new UnauthorizedException("You are not authorized for this event"));
        if (member.getRole() != EventRole.ORGANIZER) {
            throw new UnauthorizedException("Only the event organizer can perform this operation");
        }
    }

    @Transactional
    public Round closeRound(Long eventId, Long roundId, Long currentUserId) {
        verifyOrganizer(eventId, currentUserId);

        Round round = roundRepository.findById(roundId)
                .orElseThrow(() -> new ResourceNotFoundException("Round not found with id: " + roundId));

        if (!round.getEvent().getId().equals(eventId)) {
            throw new UnauthorizedException("Round does not belong to this event");
        }

        if (round.getEvent().getStatus() != EventStatus.JUDGING) {
            throw new BusinessRuleViolationException("Round can only be closed while event is in JUDGING status");
        }

        if (round.getStatus() != RoundStatus.ACTIVE) {
            throw new BusinessRuleViolationException("Only an ACTIVE round can be closed (current status: " + round.getStatus() + ")");
        }

        List<Panel> panels = panelRepository.findByRoundId(roundId);
        List<Criterion> criteria = criterionRepository.findByRoundId(roundId);

        if (panels.isEmpty()) {
            throw new BusinessRuleViolationException("Round has no panels");
        }
        if (criteria.isEmpty()) {
            throw new BusinessRuleViolationException("Round has no criteria");
        }

        // Validate that every judge in every panel scored every non-disqualified team on every criterion
        List<String> missingScores = new ArrayList<>();

        for (Panel panel : panels) {
            List<PanelJudge> judges = panelJudgeRepository.findByPanelId(panel.getId());
            List<PanelTeam> panelTeams = panelTeamRepository.findByPanelId(panel.getId());

            for (PanelJudge pj : judges) {
                EventMember judge = pj.getJudgeMember();
                for (PanelTeam pt : panelTeams) {
                    Team team = pt.getTeam();
                    if (team.isDisqualified()) {
                        continue;
                    }
                    for (Criterion criterion : criteria) {
                        Optional<Score> score = scoreRepository.findByJudgeMemberIdAndTeamIdAndCriterionId(
                                judge.getId(), team.getId(), criterion.getId()
                        );
                        if (score.isEmpty()) {
                            missingScores.add(String.format(
                                    "Judge '%s' (%s) has not scored team '%s' on criterion '%s' (Panel: %s)",
                                    judge.getUser().getName(), judge.getUser().getEmail(),
                                    team.getName(), criterion.getName(), panel.getName()
                            ));
                        }
                    }
                }
            }
        }

        if (!missingScores.isEmpty()) {
            String details = String.join("; ", missingScores);
            throw new BusinessRuleViolationException("Cannot close round. Missing scores detected: " + details);
        }

        // Compute weighted average and ranks per panel
        for (Panel panel : panels) {
            List<PanelJudge> judges = panelJudgeRepository.findByPanelId(panel.getId());
            List<PanelTeam> panelTeams = panelTeamRepository.findByPanelId(panel.getId());

            List<TeamScoreRecord> scoredTeams = new ArrayList<>();

            for (PanelTeam pt : panelTeams) {
                Team team = pt.getTeam();
                if (team.isDisqualified()) {
                    RoundResult result = roundResultRepository.findByRoundIdAndTeamId(roundId, team.getId())
                            .orElse(new RoundResult(round, panel, team, null, null, RoundResultStatus.DISQUALIFIED, team.getDisqualifyReason()));
                    result.setStatus(RoundResultStatus.DISQUALIFIED);
                    result.setWeightedAvg(null);
                    result.setRankInPanel(null);
                    result.setReason(team.getDisqualifyReason());
                    roundResultRepository.save(result);
                    continue;
                }

                // Calculate mean of judges' weighted totals
                double sumOfJudgeTotals = 0.0;
                int judgeCount = judges.size();

                for (PanelJudge pj : judges) {
                    EventMember judge = pj.getJudgeMember();
                    double judgeTotal = 0.0;
                    for (Criterion criterion : criteria) {
                        Score score = scoreRepository.findByJudgeMemberIdAndTeamIdAndCriterionId(
                                judge.getId(), team.getId(), criterion.getId()
                        ).orElseThrow();
                        judgeTotal += (score.getValue() / (double) criterion.getMaxScore()) * (double) criterion.getWeight();
                    }
                    sumOfJudgeTotals += judgeTotal;
                }

                double weightedAvg = judgeCount > 0 ? (sumOfJudgeTotals / judgeCount) : 0.0;
                BigDecimal bd = BigDecimal.valueOf(weightedAvg).setScale(2, RoundingMode.HALF_UP);
                scoredTeams.add(new TeamScoreRecord(team, bd.doubleValue()));
            }

            // Rank within panel: descending weightedAvg, tie-break earlier team createdAt wins
            scoredTeams.sort((a, b) -> {
                int scoreComp = Double.compare(b.weightedAvg, a.weightedAvg);
                if (scoreComp != 0) {
                    return scoreComp;
                }
                int dateComp = a.team.getCreatedAt().compareTo(b.team.getCreatedAt());
                if (dateComp != 0) {
                    return dateComp;
                }
                return a.team.getId().compareTo(b.team.getId());
            });

            int advanceCutoff = round.getAdvancePerPanel() != null ? round.getAdvancePerPanel() : 2;
            for (int i = 0; i < scoredTeams.size(); i++) {
                TeamScoreRecord rec = scoredTeams.get(i);
                int rank = i + 1;
                RoundResultStatus initialStatus = (rank <= advanceCutoff) ? RoundResultStatus.QUALIFIED : RoundResultStatus.ELIMINATED;

                RoundResult result = roundResultRepository.findByRoundIdAndTeamId(roundId, rec.team.getId())
                        .orElse(new RoundResult(round, panel, rec.team, rec.weightedAvg, rank, initialStatus, null));

                result.setWeightedAvg(rec.weightedAvg);
                result.setRankInPanel(rank);
                result.setStatus(initialStatus);
                roundResultRepository.save(result);
            }
        }

        round.setStatus(RoundStatus.CLOSED);
        return roundRepository.save(round);
    }

    @Transactional
    public void advanceTopN(Long eventId, Long roundId, int n, Long currentUserId) {
        verifyOrganizer(eventId, currentUserId);

        Round round = roundRepository.findById(roundId)
                .orElseThrow(() -> new ResourceNotFoundException("Round not found: " + roundId));

        if (!round.getEvent().getId().equals(eventId)) {
            throw new UnauthorizedException("Round does not belong to this event");
        }

        if (round.getStatus() != RoundStatus.CLOSED) {
            throw new BusinessRuleViolationException("Round must be CLOSED to advance teams");
        }

        round.setAdvancePerPanel(n);
        roundRepository.save(round);

        List<RoundResult> results = roundResultRepository.findByRoundIdOrderByRankInPanelAsc(roundId);
        for (RoundResult res : results) {
            if (res.getStatus() == RoundResultStatus.DISQUALIFIED || res.getTeam().isDisqualified()) {
                continue;
            }
            if (res.getRankInPanel() != null && res.getRankInPanel() <= n) {
                res.setStatus(RoundResultStatus.QUALIFIED);
            } else {
                res.setStatus(RoundResultStatus.ELIMINATED);
            }
            roundResultRepository.save(res);
        }
    }

    @Transactional
    public RoundResult toggleQualification(Long eventId, Long roundId, Long resultId, Long currentUserId) {
        verifyOrganizer(eventId, currentUserId);

        RoundResult result = roundResultRepository.findById(resultId)
                .orElseThrow(() -> new ResourceNotFoundException("Result not found: " + resultId));

        if (!result.getRound().getId().equals(roundId) || !result.getRound().getEvent().getId().equals(eventId)) {
            throw new UnauthorizedException("Result does not belong to this event/round");
        }

        if (result.getTeam().isDisqualified()) {
            throw new BusinessRuleViolationException("Cannot change qualification status of a disqualified team");
        }

        if (result.getStatus() == RoundResultStatus.QUALIFIED) {
            result.setStatus(RoundResultStatus.ELIMINATED);
        } else {
            result.setStatus(RoundResultStatus.QUALIFIED);
        }

        return roundResultRepository.save(result);
    }

    @Transactional(readOnly = true)
    public List<RoundResult> getResultsForRound(Long roundId) {
        return roundResultRepository.findByRoundIdOrderByRankInPanelAsc(roundId);
    }

    private static class TeamScoreRecord {
        final Team team;
        final double weightedAvg;

        TeamScoreRecord(Team team, double weightedAvg) {
            this.team = team;
            this.weightedAvg = weightedAvg;
        }
    }
}
