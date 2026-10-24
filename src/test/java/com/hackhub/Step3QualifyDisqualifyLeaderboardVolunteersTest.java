package com.hackhub;

import com.hackhub.exception.BusinessRuleViolationException;
import com.hackhub.exception.UnauthorizedException;
import com.hackhub.model.dto.*;
import com.hackhub.model.entity.*;
import com.hackhub.model.enums.EventRole;
import com.hackhub.model.enums.EventStatus;
import com.hackhub.model.enums.RoundResultStatus;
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

import java.time.LocalDateTime;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

@SpringBootTest
@ActiveProfiles("test")
@Transactional
class Step3QualifyDisqualifyLeaderboardVolunteersTest {

    @Autowired
    private UserService userService;
    @Autowired
    private EventService eventService;
    @Autowired
    private TeamService teamService;
    @Autowired
    private TeamRepository teamRepository;
    @Autowired
    private RoundService roundService;
    @Autowired
    private PanelService panelService;
    @Autowired
    private ScoringService scoringService;
    @Autowired
    private RoundResultService roundResultService;
    @Autowired
    private LeaderboardService leaderboardService;
    @Autowired
    private EventMemberRepository eventMemberRepository;

    private User organizer;
    private User judge1;
    private User volunteer;
    private User participant1;
    private User participant2;
    private User participant3;

    private Event event;
    private EventMember judgeMember;
    private EventMember volunteerMember;
    private Team teamAlpha;
    private Team teamBeta;
    private Team teamGamma;

    @BeforeEach
    void setUp() {
        organizer = userService.register(new RegisterDto("Org 3", "org3@test.com", "Password123!"));
        judge1 = userService.register(new RegisterDto("Judge 3", "judge3@test.com", "Password123!"));
        volunteer = userService.register(new RegisterDto("Vol 3", "vol3@test.com", "Password123!"));
        participant1 = userService.register(new RegisterDto("P1", "p1_s3@test.com", "Password123!"));
        participant2 = userService.register(new RegisterDto("P2", "p2_s3@test.com", "Password123!"));
        participant3 = userService.register(new RegisterDto("P3", "p3_s3@test.com", "Password123!"));

        event = eventService.createEvent(new EventCreateDto("Step 3 Hackathon", "Testing step 3"), organizer.getId());
        judgeMember = eventService.addMember(event.getId(), judge1.getEmail(), EventRole.JUDGE, organizer.getId());
        volunteerMember = eventService.addMember(event.getId(), volunteer.getEmail(), EventRole.VOLUNTEER, organizer.getId());

        eventService.changeStatus(event.getId(), EventStatus.REGISTRATION_OPEN, organizer.getId());

        teamAlpha = teamService.registerTeam(event.getId(),
                new TeamCreateDto("Alpha", "Alpha Proj", "Desc", "https://github.com/alpha", "A1, A2"),
                participant1.getId());
        // Stagger createdAt to test deterministic tie-break
        teamAlpha.setCreatedAt(LocalDateTime.now().minusHours(2));
        teamRepository.save(teamAlpha);

        teamBeta = teamService.registerTeam(event.getId(),
                new TeamCreateDto("Beta", "Beta Proj", "Desc", "https://github.com/beta", "B1"),
                participant2.getId());
        teamBeta.setCreatedAt(LocalDateTime.now().minusHours(1));
        teamRepository.save(teamBeta);

        teamGamma = teamService.registerTeam(event.getId(),
                new TeamCreateDto("Gamma", "Gamma Proj", "Desc", "https://github.com/gamma", "G1"),
                participant3.getId());
        teamGamma.setCreatedAt(LocalDateTime.now());
        teamRepository.save(teamGamma);

        eventService.changeStatus(event.getId(), EventStatus.JUDGING, organizer.getId());
    }

    @Test
    @DisplayName("Round cannot close with missing scores; lists what is missing")
    void testRoundCannotCloseWithMissingScores() {
        Round round = roundService.createRound(event.getId(), new RoundCreateDto("Round 1", 2), organizer.getId());
        Panel panel = panelService.createPanel(event.getId(), round.getId(), "Main Panel", organizer.getId());
        panelService.assignJudgeToPanel(event.getId(), round.getId(), panel.getId(), judgeMember.getId(), organizer.getId());
        panelService.assignTeamToPanel(event.getId(), round.getId(), panel.getId(), teamAlpha.getId(), organizer.getId());
        panelService.assignTeamToPanel(event.getId(), round.getId(), panel.getId(), teamBeta.getId(), organizer.getId());

        Criterion c1 = roundService.addCriterion(event.getId(), round.getId(), new CriterionCreateDto("Innovation", 10, 50), organizer.getId());
        Criterion c2 = roundService.addCriterion(event.getId(), round.getId(), new CriterionCreateDto("Execution", 10, 50), organizer.getId());

        roundService.activateRound(event.getId(), round.getId(), organizer.getId());

        // Score only teamAlpha on c1
        scoringService.saveScore(event.getId(), new ScoreSubmitDto(teamAlpha.getId(), c1.getId(), 8.0, "Good"), judge1.getId());

        // Attempting to close must fail because teamAlpha on c2, and teamBeta on c1, c2 are missing
        BusinessRuleViolationException ex = assertThrows(BusinessRuleViolationException.class, () ->
                roundResultService.closeRound(event.getId(), round.getId(), organizer.getId()));

        assertTrue(ex.getMessage().contains("Missing scores detected"));
        assertTrue(ex.getMessage().contains("Execution"));
        assertTrue(ex.getMessage().contains("Beta"));
    }

    @Test
    @DisplayName("Per-panel ranking with tie-break (earlier createdAt wins) and advance top N")
    void testRankingTieBreakAndAdvanceTopN() {
        Round round = roundService.createRound(event.getId(), new RoundCreateDto("Round 1", 1), organizer.getId());
        Panel panel = panelService.createPanel(event.getId(), round.getId(), "Panel 1", organizer.getId());
        panelService.assignJudgeToPanel(event.getId(), round.getId(), panel.getId(), judgeMember.getId(), organizer.getId());

        panelService.assignTeamToPanel(event.getId(), round.getId(), panel.getId(), teamAlpha.getId(), organizer.getId());
        panelService.assignTeamToPanel(event.getId(), round.getId(), panel.getId(), teamBeta.getId(), organizer.getId());

        Criterion c1 = roundService.addCriterion(event.getId(), round.getId(), new CriterionCreateDto("Score Criterion", 10, 100), organizer.getId());
        roundService.activateRound(event.getId(), round.getId(), organizer.getId());

        // Give teamAlpha and teamBeta identical scores (10/10 * 100 = 100.0)
        scoringService.saveScore(event.getId(), new ScoreSubmitDto(teamAlpha.getId(), c1.getId(), 10.0, "Tied"), judge1.getId());
        scoringService.saveScore(event.getId(), new ScoreSubmitDto(teamBeta.getId(), c1.getId(), 10.0, "Tied"), judge1.getId());

        // Close round
        roundResultService.closeRound(event.getId(), round.getId(), organizer.getId());

        List<RoundResult> results = roundResultService.getResultsForRound(round.getId());
        assertEquals(2, results.size());

        // Team Alpha has earlier createdAt than Team Beta, so Alpha must be Rank 1 and Beta Rank 2
        RoundResult rank1 = results.get(0);
        RoundResult rank2 = results.get(1);

        assertEquals(teamAlpha.getId(), rank1.getTeam().getId());
        assertEquals(1, rank1.getRankInPanel());
        assertEquals(teamBeta.getId(), rank2.getTeam().getId());
        assertEquals(2, rank2.getRankInPanel());

        // Since advancePerPanel was 1: rank1 is QUALIFIED, rank2 is ELIMINATED
        assertEquals(RoundResultStatus.QUALIFIED, rank1.getStatus());
        assertEquals(RoundResultStatus.ELIMINATED, rank2.getStatus());

        // Advance top 2
        roundResultService.advanceTopN(event.getId(), round.getId(), 2, organizer.getId());
        List<RoundResult> updatedResults = roundResultService.getResultsForRound(round.getId());
        assertEquals(RoundResultStatus.QUALIFIED, updatedResults.get(0).getStatus());
        assertEquals(RoundResultStatus.QUALIFIED, updatedResults.get(1).getStatus());

        // Toggle qualification manually
        roundResultService.toggleQualification(event.getId(), round.getId(), rank2.getId(), organizer.getId());
        RoundResult toggledBeta = roundResultService.getResultsForRound(round.getId()).stream()
                .filter(r -> r.getTeam().getId().equals(teamBeta.getId()))
                .findFirst().orElseThrow();
        assertEquals(RoundResultStatus.ELIMINATED, toggledBeta.getStatus());
    }

    @Test
    @DisplayName("Disqualified team excluded from panels and ranking and can be reinstated")
    void testDisqualificationRules() {
        // Disqualify team Gamma without reason -> fails
        assertThrows(BusinessRuleViolationException.class, () ->
                teamService.disqualifyTeam(event.getId(), teamGamma.getId(), "   ", organizer.getId()));

        // Disqualify with reason
        Team disqTeam = teamService.disqualifyTeam(event.getId(), teamGamma.getId(), "Plagiarism detected", organizer.getId());
        assertTrue(disqTeam.isDisqualified());
        assertEquals("Plagiarism detected", disqTeam.getDisqualifyReason());

        Round round = roundService.createRound(event.getId(), new RoundCreateDto("Round 1", 1), organizer.getId());
        Panel panel = panelService.createPanel(event.getId(), round.getId(), "Panel Alpha", organizer.getId());

        // Attempt to assign disqualified team to panel -> fails!
        assertThrows(BusinessRuleViolationException.class, () ->
                panelService.assignTeamToPanel(event.getId(), round.getId(), panel.getId(), teamGamma.getId(), organizer.getId()));

        // Reinstate team
        Team reinstated = teamService.reinstateTeam(event.getId(), teamGamma.getId(), organizer.getId());
        assertFalse(reinstated.isDisqualified());
        assertNull(reinstated.getDisqualifyReason());

        // Now assignment succeeds
        assertDoesNotThrow(() ->
                panelService.assignTeamToPanel(event.getId(), round.getId(), panel.getId(), reinstated.getId(), organizer.getId()));
    }

    @Test
    @DisplayName("Volunteer cannot read scores; Volunteer can toggle check-in")
    void testVolunteerPermissions() {
        // Volunteer cannot submit scores
        assertThrows(UnauthorizedException.class, () ->
                scoringService.saveScore(event.getId(), new ScoreSubmitDto(teamAlpha.getId(), 1L, 5.0, "Nope"), volunteer.getId()));

        // Volunteer can toggle check-in
        assertFalse(teamAlpha.isCheckedIn());
        boolean checkedIn = teamService.toggleCheckIn(event.getId(), teamAlpha.getId(), volunteer.getId());
        assertTrue(checkedIn);
        assertTrue(teamService.getTeamById(teamAlpha.getId()).isCheckedIn());

        // Toggle back
        boolean checkedOut = teamService.toggleCheckIn(event.getId(), teamAlpha.getId(), volunteer.getId());
        assertFalse(checkedOut);
        assertFalse(teamService.getTeamById(teamAlpha.getId()).isCheckedIn());

        // Participant cannot toggle check-in
        assertThrows(UnauthorizedException.class, () ->
                teamService.toggleCheckIn(event.getId(), teamAlpha.getId(), participant1.getId()));
    }

    @Test
    @DisplayName("Leaderboard is restricted to organizer during JUDGING and public once COMPLETED")
    void testLeaderboardVisibility() {
        // During JUDGING: Organizer can view
        LeaderboardDto orgLeaderboard = leaderboardService.getLeaderboard(event.getId(), organizer.getId());
        assertNotNull(orgLeaderboard);
        assertEquals(event.getId(), orgLeaderboard.getEventId());

        // During JUDGING: Volunteer and Participant cannot view
        assertThrows(UnauthorizedException.class, () ->
                leaderboardService.getLeaderboard(event.getId(), volunteer.getId()));
        assertThrows(UnauthorizedException.class, () ->
                leaderboardService.getLeaderboard(event.getId(), participant1.getId()));
        assertThrows(UnauthorizedException.class, () ->
                leaderboardService.getLeaderboard(event.getId(), null));

        // Complete event
        eventService.changeStatus(event.getId(), EventStatus.COMPLETED, organizer.getId());

        // Now public: unauthenticated user can view
        LeaderboardDto publicLeaderboard = leaderboardService.getLeaderboard(event.getId(), null);
        assertNotNull(publicLeaderboard);
        assertEquals(EventStatus.COMPLETED.name(), publicLeaderboard.getEventStatus());
    }
}
