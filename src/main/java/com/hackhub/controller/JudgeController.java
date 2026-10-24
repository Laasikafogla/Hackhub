package com.hackhub.controller;

import com.hackhub.config.CustomUserDetails;
import com.hackhub.exception.BusinessRuleViolationException;
import com.hackhub.exception.UnauthorizedException;
import com.hackhub.model.entity.*;
import com.hackhub.model.enums.EventRole;
import com.hackhub.model.enums.EventStatus;
import com.hackhub.model.enums.RoundStatus;
import com.hackhub.repository.CriterionRepository;
import com.hackhub.repository.EventMemberRepository;
import com.hackhub.repository.PanelJudgeRepository;
import com.hackhub.repository.PanelTeamRepository;
import com.hackhub.repository.RoundRepository;
import com.hackhub.repository.ScoreRepository;
import com.hackhub.service.EventService;
import com.hackhub.service.ScoringService;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;

import java.util.*;

@Controller
@RequestMapping("/events/{id}/judge")
public class JudgeController {

    private final EventService eventService;
    private final EventMemberRepository eventMemberRepository;
    private final RoundRepository roundRepository;
    private final PanelJudgeRepository panelJudgeRepository;
    private final PanelTeamRepository panelTeamRepository;
    private final CriterionRepository criterionRepository;
    private final ScoreRepository scoreRepository;
    private final ScoringService scoringService;

    public JudgeController(EventService eventService,
                           EventMemberRepository eventMemberRepository,
                           RoundRepository roundRepository,
                           PanelJudgeRepository panelJudgeRepository,
                           PanelTeamRepository panelTeamRepository,
                           CriterionRepository criterionRepository,
                           ScoreRepository scoreRepository,
                           ScoringService scoringService) {
        this.eventService = eventService;
        this.eventMemberRepository = eventMemberRepository;
        this.roundRepository = roundRepository;
        this.panelJudgeRepository = panelJudgeRepository;
        this.panelTeamRepository = panelTeamRepository;
        this.criterionRepository = criterionRepository;
        this.scoreRepository = scoreRepository;
        this.scoringService = scoringService;
    }

    @GetMapping
    public String judgeWorkspace(@PathVariable("id") Long id,
                                 @AuthenticationPrincipal CustomUserDetails userDetails,
                                 Model model) {
        Event event = eventService.getEventById(id);

        EventMember judgeMember = eventMemberRepository.findByEventIdAndUserId(id, userDetails.getId())
                .orElseThrow(() -> new UnauthorizedException("You are not registered in this event"));

        if (judgeMember.getRole() != EventRole.JUDGE) {
            throw new UnauthorizedException("Only registered judges can access the judge workspace");
        }

        // Active round
        Optional<Round> activeRoundOpt = roundRepository.findByEventIdAndStatus(id, RoundStatus.ACTIVE);

        model.addAttribute("event", event);
        model.addAttribute("judgeMember", judgeMember);

        if (activeRoundOpt.isEmpty()) {
            model.addAttribute("activeRound", null);
            model.addAttribute("panel", null);
            model.addAttribute("teams", Collections.emptyList());
            model.addAttribute("criteria", Collections.emptyList());
            model.addAttribute("pageTitle", "Judge Workspace — " + event.getTitle());
            return "judge/workspace";
        }

        Round activeRound = activeRoundOpt.get();
        model.addAttribute("activeRound", activeRound);

        // Find judge's panel in this round
        Optional<PanelJudge> pjOpt = panelJudgeRepository.findByPanelRoundIdAndJudgeMemberId(activeRound.getId(), judgeMember.getId());
        if (pjOpt.isEmpty()) {
            model.addAttribute("panel", null);
            model.addAttribute("teams", Collections.emptyList());
            model.addAttribute("criteria", Collections.emptyList());
            model.addAttribute("pageTitle", "Judge Workspace — " + event.getTitle());
            return "judge/workspace";
        }

        Panel panel = pjOpt.get().getPanel();
        List<PanelTeam> panelTeams = panelTeamRepository.findByPanelId(panel.getId());
        List<Team> teams = panelTeams.stream()
                .map(PanelTeam::getTeam)
                .filter(t -> !t.isDisqualified())
                .toList();

        List<Criterion> criteria = criterionRepository.findByRoundId(activeRound.getId());

        // Map existing scores: key = teamId + "_" + criterionId -> Score
        List<Score> existingScores = scoreRepository.findByRoundIdAndJudgeMemberId(activeRound.getId(), judgeMember.getId());
        Map<String, Score> scoreMap = new HashMap<>();
        for (Score s : existingScores) {
            scoreMap.put(s.getTeam().getId() + "_" + s.getCriterion().getId(), s);
        }

        // Map team live weighted totals
        Map<Long, Double> teamTotals = new HashMap<>();
        for (Team t : teams) {
            double total = scoringService.calculateJudgeTeamWeightedTotal(activeRound.getId(), judgeMember.getId(), t.getId());
            teamTotals.put(t.getId(), total);
        }

        model.addAttribute("panel", panel);
        model.addAttribute("teams", teams);
        model.addAttribute("criteria", criteria);
        model.addAttribute("scoreMap", scoreMap);
        model.addAttribute("teamTotals", teamTotals);
        model.addAttribute("pageTitle", "Judge Workspace — " + event.getTitle());

        return "judge/workspace";
    }
}
