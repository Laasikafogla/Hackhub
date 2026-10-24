package com.hackhub.service;

import com.hackhub.exception.BusinessRuleViolationException;
import com.hackhub.exception.ResourceNotFoundException;
import com.hackhub.exception.UnauthorizedException;
import com.hackhub.model.entity.*;
import com.hackhub.model.enums.EventRole;
import com.hackhub.model.enums.RoundResultStatus;
import com.hackhub.model.enums.RoundStatus;
import com.hackhub.repository.*;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Comparator;
import java.util.List;
import java.util.Optional;
import java.util.stream.Collectors;

@Service
public class PanelService {

    private final PanelRepository panelRepository;
    private final PanelJudgeRepository panelJudgeRepository;
    private final PanelTeamRepository panelTeamRepository;
    private final RoundRepository roundRepository;
    private final TeamRepository teamRepository;
    private final EventMemberRepository eventMemberRepository;
    private final RoundResultRepository roundResultRepository;

    public PanelService(PanelRepository panelRepository,
                        PanelJudgeRepository panelJudgeRepository,
                        PanelTeamRepository panelTeamRepository,
                        RoundRepository roundRepository,
                        TeamRepository teamRepository,
                        EventMemberRepository eventMemberRepository,
                        RoundResultRepository roundResultRepository) {
        this.panelRepository = panelRepository;
        this.panelJudgeRepository = panelJudgeRepository;
        this.panelTeamRepository = panelTeamRepository;
        this.roundRepository = roundRepository;
        this.teamRepository = teamRepository;
        this.eventMemberRepository = eventMemberRepository;
        this.roundResultRepository = roundResultRepository;
    }

    private void verifyOrganizer(Long eventId, Long currentUserId) {
        EventMember member = eventMemberRepository.findByEventIdAndUserId(eventId, currentUserId)
                .orElseThrow(() -> new UnauthorizedException("You are not authorized for this event"));
        if (member.getRole() != EventRole.ORGANIZER) {
            throw new UnauthorizedException("Only the event organizer can perform this operation");
        }
    }

    @Transactional
    public Panel createPanel(Long eventId, Long roundId, String name, Long currentUserId) {
        verifyOrganizer(eventId, currentUserId);

        Round round = roundRepository.findById(roundId)
                .orElseThrow(() -> new ResourceNotFoundException("Round not found with id: " + roundId));

        if (!round.getEvent().getId().equals(eventId)) {
            throw new UnauthorizedException("Round does not belong to this event");
        }

        if (round.getStatus() == RoundStatus.CLOSED) {
            throw new BusinessRuleViolationException("Cannot add panels to a closed round");
        }

        Panel panel = new Panel(round, name.trim());
        return panelRepository.save(panel);
    }

    @Transactional
    public PanelJudge assignJudgeToPanel(Long eventId, Long roundId, Long panelId, Long judgeMemberId, Long currentUserId) {
        verifyOrganizer(eventId, currentUserId);

        Panel panel = panelRepository.findById(panelId)
                .orElseThrow(() -> new ResourceNotFoundException("Panel not found with id: " + panelId));

        if (!panel.getRound().getId().equals(roundId) || !panel.getRound().getEvent().getId().equals(eventId)) {
            throw new UnauthorizedException("Panel does not belong to this event/round");
        }

        EventMember judgeMember = eventMemberRepository.findById(judgeMemberId)
                .orElseThrow(() -> new ResourceNotFoundException("Judge member not found: " + judgeMemberId));

        if (!judgeMember.getEvent().getId().equals(eventId) || judgeMember.getRole() != EventRole.JUDGE) {
            throw new BusinessRuleViolationException("Selected member is not a registered judge for this event");
        }

        if (panelJudgeRepository.existsByPanelIdAndJudgeMemberId(panelId, judgeMemberId)) {
            throw new BusinessRuleViolationException("Judge is already assigned to this panel");
        }

        PanelJudge panelJudge = new PanelJudge(panel, judgeMember);
        return panelJudgeRepository.save(panelJudge);
    }

    @Transactional
    public void removeJudgeFromPanel(Long eventId, Long roundId, Long panelId, Long judgeMemberId, Long currentUserId) {
        verifyOrganizer(eventId, currentUserId);

        PanelJudge panelJudge = panelJudgeRepository.findByPanelIdAndJudgeMemberId(panelId, judgeMemberId)
                .orElseThrow(() -> new ResourceNotFoundException("Judge assignment not found"));

        panelJudgeRepository.delete(panelJudge);
    }

    @Transactional
    public PanelTeam assignTeamToPanel(Long eventId, Long roundId, Long panelId, Long teamId, Long currentUserId) {
        verifyOrganizer(eventId, currentUserId);

        Panel panel = panelRepository.findById(panelId)
                .orElseThrow(() -> new ResourceNotFoundException("Panel not found with id: " + panelId));

        Round round = panel.getRound();
        if (!round.getId().equals(roundId) || !round.getEvent().getId().equals(eventId)) {
            throw new UnauthorizedException("Panel does not belong to this event/round");
        }

        if (round.getStatus() == RoundStatus.CLOSED) {
            throw new BusinessRuleViolationException("Cannot change team assignments in a closed round");
        }

        Team team = teamRepository.findById(teamId)
                .orElseThrow(() -> new ResourceNotFoundException("Team not found with id: " + teamId));

        if (!team.getEvent().getId().equals(eventId)) {
            throw new UnauthorizedException("Team does not belong to this event");
        }

        if (team.isDisqualified()) {
            throw new BusinessRuleViolationException("Disqualified teams cannot be assigned to panels");
        }

        // Check eligibility for round > 1
        if (round.getNumber() > 1) {
            Round prevRound = roundRepository.findByEventIdAndNumber(eventId, round.getNumber() - 1)
                    .orElseThrow(() -> new BusinessRuleViolationException("Previous round not found"));

            Optional<RoundResult> prevResult = roundResultRepository.findByRoundIdAndTeamId(prevRound.getId(), teamId);
            if (prevResult.isEmpty() || prevResult.get().getStatus() != RoundResultStatus.QUALIFIED) {
                throw new BusinessRuleViolationException("Only teams QUALIFIED from the previous round can be placed in this round's panels");
            }
        }

        // A team is in at most one panel per round
        if (panelTeamRepository.existsByPanelRoundIdAndTeamId(roundId, teamId)) {
            throw new BusinessRuleViolationException("This team is already assigned to a panel in Round " + round.getNumber());
        }

        PanelTeam panelTeam = new PanelTeam(panel, team);
        return panelTeamRepository.save(panelTeam);
    }

    @Transactional
    public void removeTeamFromPanel(Long eventId, Long roundId, Long panelId, Long teamId, Long currentUserId) {
        verifyOrganizer(eventId, currentUserId);

        PanelTeam panelTeam = panelTeamRepository.findByPanelIdAndTeamId(panelId, teamId)
                .orElseThrow(() -> new ResourceNotFoundException("Team assignment not found in this panel"));

        panelTeamRepository.delete(panelTeam);
    }

    @Transactional
    public void autoBalanceTeams(Long eventId, Long roundId, Long currentUserId) {
        verifyOrganizer(eventId, currentUserId);

        Round round = roundRepository.findById(roundId)
                .orElseThrow(() -> new ResourceNotFoundException("Round not found with id: " + roundId));

        if (!round.getEvent().getId().equals(eventId)) {
            throw new UnauthorizedException("Round does not belong to this event");
        }

        if (round.getStatus() == RoundStatus.CLOSED) {
            throw new BusinessRuleViolationException("Cannot auto-balance teams in a closed round");
        }

        List<Panel> panels = panelRepository.findByRoundId(roundId);
        panels.sort(Comparator.comparing(Panel::getId));
        if (panels.isEmpty()) {
            throw new BusinessRuleViolationException("Round must have at least one panel before auto-balancing");
        }

        // Determine eligible teams deterministically
        List<Team> eligibleTeams;
        if (round.getNumber() == 1) {
            eligibleTeams = teamRepository.findByEventIdAndDisqualifiedFalseOrderByCreatedAtAsc(eventId);
        } else {
            Round prevRound = roundRepository.findByEventIdAndNumber(eventId, round.getNumber() - 1)
                    .orElseThrow(() -> new BusinessRuleViolationException("Previous round not found"));

            List<RoundResult> qualifiedResults = roundResultRepository.findByRoundIdAndStatus(prevRound.getId(), RoundResultStatus.QUALIFIED);
            eligibleTeams = qualifiedResults.stream()
                    .map(RoundResult::getTeam)
                    .filter(t -> !t.isDisqualified())
                    .sorted(Comparator.comparing(Team::getCreatedAt).thenComparing(Team::getId))
                    .collect(Collectors.toList());
        }

        if (eligibleTeams.isEmpty()) {
            throw new BusinessRuleViolationException("No eligible teams available to assign for this round");
        }

        // Clear existing panel assignments in this round
        panelTeamRepository.deleteByPanelRoundId(roundId);

        // Deterministic round-robin distribution
        int numPanels = panels.size();
        for (int i = 0; i < eligibleTeams.size(); i++) {
            Team team = eligibleTeams.get(i);
            Panel panel = panels.get(i % numPanels);
            panelTeamRepository.save(new PanelTeam(panel, team));
        }
    }

    @Transactional(readOnly = true)
    public List<Panel> getPanelsForRound(Long roundId) {
        return panelRepository.findByRoundId(roundId);
    }

    @Transactional(readOnly = true)
    public List<PanelJudge> getJudgesForPanel(Long panelId) {
        return panelJudgeRepository.findByPanelId(panelId);
    }

    @Transactional(readOnly = true)
    public List<PanelTeam> getTeamsForPanel(Long panelId) {
        return panelTeamRepository.findByPanelId(panelId);
    }

    @Transactional(readOnly = true)
    public Optional<Panel> getJudgePanelForRound(Long roundId, Long judgeMemberId) {
        return panelJudgeRepository.findByPanelRoundIdAndJudgeMemberId(roundId, judgeMemberId)
                .map(PanelJudge::getPanel);
    }
}
