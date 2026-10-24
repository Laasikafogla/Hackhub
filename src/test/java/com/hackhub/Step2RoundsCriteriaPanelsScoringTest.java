package com.hackhub;

import com.hackhub.exception.BusinessRuleViolationException;
import com.hackhub.exception.UnauthorizedException;
import com.hackhub.model.dto.*;
import com.hackhub.model.entity.*;
import com.hackhub.model.enums.EventRole;
import com.hackhub.model.enums.EventStatus;
import com.hackhub.model.enums.RoundStatus;
import com.hackhub.repository.*;
import com.hackhub.service.*;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

@SpringBootTest
@ActiveProfiles("test")
@Transactional
class Step2RoundsCriteriaPanelsScoringTest {

    @Autowired
    private UserService userService;
    @Autowired
    private EventService eventService;
    @Autowired
    private TeamService teamService;
    @Autowired
    private RoundService roundService;
    @Autowired
    private PanelService panelService;
    @Autowired
    private ScoringService scoringService;
    @Autowired
    private EventMemberRepository eventMemberRepository;
    @Autowired
    private RoundRepository roundRepository;

    private User organizer;
    private User judge1;
    private User judge2;
    private User participant1;
    private User participant2;
    private Event event;
    private EventMember judgeMember1;
    private EventMember judgeMember2;
    private Team team1;
    private Team team2;

    @BeforeEach
    void setUp() {
        organizer = userService.register(new RegisterDto("Organizer 2", "org2@test.com", "Password123!"));
        judge1 = userService.register(new RegisterDto("Judge 1", "judge1_step2@test.com", "Password123!"));
        judge2 = userService.register(new RegisterDto("Judge 2", "judge2_step2@test.com", "Password123!"));
        participant1 = userService.register(new RegisterDto("P1", "p1_step2@test.com", "Password123!"));
        participant2 = userService.register(new RegisterDto("P2", "p2_step2@test.com", "Password123!"));

        event = eventService.createEvent(new EventCreateDto("Step 2 Hack", "Hackathon for testing Step 2"), organizer.getId());
        judgeMember1 = eventService.addMember(event.getId(), judge1.getEmail(), EventRole.JUDGE, organizer.getId());
        judgeMember2 = eventService.addMember(event.getId(), judge2.getEmail(), EventRole.JUDGE, organizer.getId());

        eventService.changeStatus(event.getId(), EventStatus.REGISTRATION_OPEN, organizer.getId());

        team1 = teamService.registerTeam(event.getId(),
                new TeamCreateDto("Team Apex", "Apex App", "Apex description", "https://github.com/apex/app", "Alice, Bob"),
                participant1.getId());

        team2 = teamService.registerTeam(event.getId(),
                new TeamCreateDto("Team Bolt", "Bolt App", "Bolt description", "https://github.com/bolt/app", "Charlie"),
                participant2.getId());

        eventService.changeStatus(event.getId(), EventStatus.JUDGING, organizer.getId());
    }

    @Test
    @DisplayName("Criteria weights must total exactly 100 before round can be activated")
    void testCriteriaWeightsValidation() {
        Round round = roundService.createRound(event.getId(), new RoundCreateDto("Round 1", 2), organizer.getId());

        // Add panel
        panelService.createPanel(event.getId(), round.getId(), "Panel Alpha", organizer.getId());

        // Criteria totaling 80 (not 100)
        roundService.addCriterion(event.getId(), round.getId(), new CriterionCreateDto("Innovation", 10, 50), organizer.getId());
        roundService.addCriterion(event.getId(), round.getId(), new CriterionCreateDto("Technical", 10, 30), organizer.getId());

        // Attempting to activate with 80% total weight must fail
        assertThrows(BusinessRuleViolationException.class, () ->
                roundService.activateRound(event.getId(), round.getId(), organizer.getId()));

        // Add remaining 20%
        roundService.addCriterion(event.getId(), round.getId(), new CriterionCreateDto("Presentation", 10, 20), organizer.getId());

        // Now total weight is 100%, activation succeeds
        Round activated = roundService.activateRound(event.getId(), round.getId(), organizer.getId());
        assertEquals(RoundStatus.ACTIVE, activated.getStatus());
    }

    @Test
    @DisplayName("Judge cannot edit criteria; Criteria lock permanently after first score is saved")
    void testCriteriaLockAfterFirstScore() {
        Round round = roundService.createRound(event.getId(), new RoundCreateDto("Round 1", 2), organizer.getId());
        Panel panel = panelService.createPanel(event.getId(), round.getId(), "Panel Alpha", organizer.getId());
        panelService.assignJudgeToPanel(event.getId(), round.getId(), panel.getId(), judgeMember1.getId(), organizer.getId());
        panelService.assignTeamToPanel(event.getId(), round.getId(), panel.getId(), team1.getId(), organizer.getId());

        Criterion c1 = roundService.addCriterion(event.getId(), round.getId(), new CriterionCreateDto("Quality", 10, 60), organizer.getId());
        Criterion c2 = roundService.addCriterion(event.getId(), round.getId(), new CriterionCreateDto("Impact", 10, 40), organizer.getId());

        // Judge cannot add/edit criteria (throws UnauthorizedException)
        assertThrows(UnauthorizedException.class, () ->
                roundService.addCriterion(event.getId(), round.getId(), new CriterionCreateDto("Extra", 10, 10), judge1.getId()));

        roundService.activateRound(event.getId(), round.getId(), organizer.getId());

        // Judge submits a score
        scoringService.saveScore(event.getId(), new ScoreSubmitDto(team1.getId(), c1.getId(), 8.0, "Great work"), judge1.getId());

        // After first score is saved, criteria are permanently locked
        assertThrows(BusinessRuleViolationException.class, () ->
                roundService.addCriterion(event.getId(), round.getId(), new CriterionCreateDto("Late Criterion", 10, 10), organizer.getId()));
    }

    @Test
    @DisplayName("Final round must have exactly one panel enforced when activated")
    void testFinalRoundOnePanelEnforcement() {
        // Event with 1 round: that round is the final round
        Round finalRound = roundService.createRound(event.getId(), new RoundCreateDto("Finals", 1), organizer.getId());
        roundService.addCriterion(event.getId(), finalRound.getId(), new CriterionCreateDto("Overall", 100, 100), organizer.getId());

        // Create 2 panels in final round
        Panel p1 = panelService.createPanel(event.getId(), finalRound.getId(), "Panel 1", organizer.getId());
        Panel p2 = panelService.createPanel(event.getId(), finalRound.getId(), "Panel 2", organizer.getId());

        // Activating final round with 2 panels must fail
        assertThrows(BusinessRuleViolationException.class, () ->
                roundService.activateRound(event.getId(), finalRound.getId(), organizer.getId()));
    }

    @Test
    @DisplayName("Judge cannot see or score teams outside their panel; Judge can edit own score while ACTIVE; Weighted score calculation")
    void testJudgeScoringAndPanelScoping() {
        // Round with 2 rounds planned, so Round 1 can have multiple panels
        Round r1 = roundService.createRound(event.getId(), new RoundCreateDto("Round 1", 1), organizer.getId());
        Round r2 = roundService.createRound(event.getId(), new RoundCreateDto("Finals", 1), organizer.getId());

        Panel pAlpha = panelService.createPanel(event.getId(), r1.getId(), "Panel Alpha", organizer.getId());
        Panel pBeta = panelService.createPanel(event.getId(), r1.getId(), "Panel Beta", organizer.getId());

        // Judge 1 assigned to Panel Alpha; Judge 2 assigned to Panel Beta
        panelService.assignJudgeToPanel(event.getId(), r1.getId(), pAlpha.getId(), judgeMember1.getId(), organizer.getId());
        panelService.assignJudgeToPanel(event.getId(), r1.getId(), pBeta.getId(), judgeMember2.getId(), organizer.getId());

        // Team 1 in Panel Alpha; Team 2 in Panel Beta
        panelService.assignTeamToPanel(event.getId(), r1.getId(), pAlpha.getId(), team1.getId(), organizer.getId());
        panelService.assignTeamToPanel(event.getId(), r1.getId(), pBeta.getId(), team2.getId(), organizer.getId());

        // Criteria: C1 (max 10, weight 40), C2 (max 20, weight 60) -> weights sum to 100
        Criterion c1 = roundService.addCriterion(event.getId(), r1.getId(), new CriterionCreateDto("Functionality", 10, 40), organizer.getId());
        Criterion c2 = roundService.addCriterion(event.getId(), r1.getId(), new CriterionCreateDto("UI/UX", 20, 60), organizer.getId());

        roundService.activateRound(event.getId(), r1.getId(), organizer.getId());

        // Judge 1 attempts to score Team 2 (in Panel Beta) -> rejected!
        assertThrows(UnauthorizedException.class, () ->
                scoringService.saveScore(event.getId(), new ScoreSubmitDto(team2.getId(), c1.getId(), 8.0, "Sneak score"), judge1.getId()));

        // Judge 1 scores Team 1 on C1 (8/10 -> 8/10 * 40 = 32.0)
        ScoreResponseDto resp1 = scoringService.saveScore(event.getId(), new ScoreSubmitDto(team1.getId(), c1.getId(), 8.0, "Good job"), judge1.getId());
        assertEquals(32.0, resp1.getTeamWeightedTotal());

        // Judge 1 scores Team 1 on C2 (15/20 -> 15/20 * 60 = 45.0) -> total = 32 + 45 = 77.0
        ScoreResponseDto resp2 = scoringService.saveScore(event.getId(), new ScoreSubmitDto(team1.getId(), c2.getId(), 15.0, "Decent UI"), judge1.getId());
        assertEquals(77.0, resp2.getTeamWeightedTotal());

        // Judge 1 EDITS own score on C1 from 8.0 to 10.0 (10/10 * 40 = 40.0) -> new total = 40 + 45 = 85.0
        ScoreResponseDto respEdit = scoringService.saveScore(event.getId(), new ScoreSubmitDto(team1.getId(), c1.getId(), 10.0, "Flawless functionality"), judge1.getId());
        assertEquals(85.0, respEdit.getTeamWeightedTotal());

        // Close round manually in DB to test that scores cannot be submitted after CLOSED
        r1.setStatus(RoundStatus.CLOSED);
        roundRepository.save(r1);

        assertThrows(BusinessRuleViolationException.class, () ->
                scoringService.saveScore(event.getId(), new ScoreSubmitDto(team1.getId(), c1.getId(), 5.0, "Late edit"), judge1.getId()));
    }

    @Test
    @DisplayName("Deterministic auto-balance teams across panels distributes evenly")
    void testAutoBalanceTeams() {
        Round r1 = roundService.createRound(event.getId(), new RoundCreateDto("Prelims", 1), organizer.getId());
        Panel p1 = panelService.createPanel(event.getId(), r1.getId(), "Panel 1", organizer.getId());
        Panel p2 = panelService.createPanel(event.getId(), r1.getId(), "Panel 2", organizer.getId());

        panelService.autoBalanceTeams(event.getId(), r1.getId(), organizer.getId());

        List<PanelTeam> p1Teams = panelService.getTeamsForPanel(p1.getId());
        List<PanelTeam> p2Teams = panelService.getTeamsForPanel(p2.getId());

        // 2 teams distributed into 2 panels -> 1 each
        assertEquals(1, p1Teams.size());
        assertEquals(1, p2Teams.size());
        assertNotEquals(p1Teams.get(0).getTeam().getId(), p2Teams.get(0).getTeam().getId());
    }
}
