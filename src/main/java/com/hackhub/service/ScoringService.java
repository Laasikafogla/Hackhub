package com.hackhub.service;

import com.hackhub.exception.BusinessRuleViolationException;
import com.hackhub.exception.ResourceNotFoundException;
import com.hackhub.exception.UnauthorizedException;
import com.hackhub.model.dto.ScoreResponseDto;
import com.hackhub.model.dto.ScoreSubmitDto;
import com.hackhub.model.entity.*;
import com.hackhub.model.enums.EventRole;
import com.hackhub.model.enums.EventStatus;
import com.hackhub.model.enums.RoundStatus;
import com.hackhub.repository.*;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Optional;

@Service
public class ScoringService {

    private final ScoreRepository scoreRepository;
    private final RoundRepository roundRepository;
    private final CriterionRepository criterionRepository;
    private final PanelJudgeRepository panelJudgeRepository;
    private final PanelTeamRepository panelTeamRepository;
    private final EventMemberRepository eventMemberRepository;
    private final TeamRepository teamRepository;

    public ScoringService(ScoreRepository scoreRepository,
                          RoundRepository roundRepository,
                          CriterionRepository criterionRepository,
                          PanelJudgeRepository panelJudgeRepository,
                          PanelTeamRepository panelTeamRepository,
                          EventMemberRepository eventMemberRepository,
                          TeamRepository teamRepository) {
        this.scoreRepository = scoreRepository;
        this.roundRepository = roundRepository;
        this.criterionRepository = criterionRepository;
        this.panelJudgeRepository = panelJudgeRepository;
        this.panelTeamRepository = panelTeamRepository;
        this.eventMemberRepository = eventMemberRepository;
        this.teamRepository = teamRepository;
    }

    @Transactional
    public ScoreResponseDto saveScore(Long eventId, ScoreSubmitDto dto, Long currentUserId) {
        // Verify current user is a JUDGE in this event
        EventMember judgeMember = eventMemberRepository.findByEventIdAndUserId(eventId, currentUserId)
                .orElseThrow(() -> new UnauthorizedException("You are not registered in this event"));

        if (judgeMember.getRole() != EventRole.JUDGE) {
            throw new UnauthorizedException("Only registered judges can enter scores");
        }

        Criterion criterion = criterionRepository.findById(dto.getCriterionId())
                .orElseThrow(() -> new ResourceNotFoundException("Criterion not found: " + dto.getCriterionId()));

        Round round = criterion.getRound();
        Event event = round.getEvent();

        if (!event.getId().equals(eventId)) {
            throw new UnauthorizedException("Criterion does not belong to this event");
        }

        // Scores are rejected when round is not ACTIVE or event is not JUDGING
        if (event.getStatus() != EventStatus.JUDGING) {
            throw new BusinessRuleViolationException("Scores can only be submitted when event is in JUDGING status (current status: " + event.getStatus() + ")");
        }

        if (round.getStatus() != RoundStatus.ACTIVE) {
            throw new BusinessRuleViolationException("Scores can only be submitted or modified when round is ACTIVE (current status: " + round.getStatus() + ")");
        }

        // Validate score value bounds
        if (dto.getValue() < 0 || dto.getValue() > criterion.getMaxScore()) {
            throw new BusinessRuleViolationException(
                    String.format("Score value %.2f is out of bounds for criterion '%s' (allowed: 0 to %d)",
                            dto.getValue(), criterion.getName(), criterion.getMaxScore())
            );
        }

        // Find the judge's panel in this round
        PanelJudge panelJudge = panelJudgeRepository.findByPanelRoundIdAndJudgeMemberId(round.getId(), judgeMember.getId())
                .orElseThrow(() -> new UnauthorizedException("You are not assigned to any panel in Round " + round.getNumber()));

        Panel judgePanel = panelJudge.getPanel();

        // Check that team is in this panel
        Team team = teamRepository.findById(dto.getTeamId())
                .orElseThrow(() -> new ResourceNotFoundException("Team not found: " + dto.getTeamId()));

        if (!team.getEvent().getId().equals(eventId)) {
            throw new UnauthorizedException("Team does not belong to this event");
        }

        if (team.isDisqualified()) {
            throw new BusinessRuleViolationException("Cannot score a disqualified team");
        }

        boolean teamInPanel = panelTeamRepository.findByPanelIdAndTeamId(judgePanel.getId(), team.getId()).isPresent();
        if (!teamInPanel) {
            throw new UnauthorizedException("You cannot score teams outside your assigned panel");
        }

        // Find existing score or create new one (allows editing own scores)
        Score score = scoreRepository.findByJudgeMemberIdAndTeamIdAndCriterionId(judgeMember.getId(), team.getId(), criterion.getId())
                .orElse(new Score(round, judgePanel, judgeMember, team, criterion, dto.getValue(), dto.getComment()));

        score.setValue(dto.getValue());
        score.setComment(dto.getComment());
        Score savedScore = scoreRepository.save(score);

        // Compute live weighted total for this judge and this team
        double weightedTotal = calculateJudgeTeamWeightedTotal(round.getId(), judgeMember.getId(), team.getId());

        return new ScoreResponseDto(
                true,
                savedScore.getId(),
                team.getId(),
                criterion.getId(),
                savedScore.getValue(),
                savedScore.getComment(),
                weightedTotal,
                "Score saved successfully"
        );
    }

    @Transactional(readOnly = true)
    public double calculateJudgeTeamWeightedTotal(Long roundId, Long judgeMemberId, Long teamId) {
        List<Criterion> criteria = criterionRepository.findByRoundId(roundId);
        double total = 0.0;
        for (Criterion c : criteria) {
            Optional<Score> s = scoreRepository.findByJudgeMemberIdAndTeamIdAndCriterionId(judgeMemberId, teamId, c.getId());
            if (s.isPresent() && c.getMaxScore() > 0) {
                total += (s.get().getValue() / (double) c.getMaxScore()) * (double) c.getWeight();
            }
        }
        return Math.round(total * 100.0) / 100.0;
    }

    @Transactional(readOnly = true)
    public List<Score> getScoresForJudgeInRound(Long roundId, Long judgeMemberId) {
        // Judges see only their own scores
        return scoreRepository.findByRoundIdAndJudgeMemberId(roundId, judgeMemberId);
    }
}
