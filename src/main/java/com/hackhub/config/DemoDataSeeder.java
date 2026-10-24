package com.hackhub.config;

import com.hackhub.model.dto.*;
import com.hackhub.model.entity.*;
import com.hackhub.model.enums.EventRole;
import com.hackhub.model.enums.EventStatus;
import com.hackhub.service.*;
import org.springframework.boot.CommandLineRunner;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Component;

import java.time.LocalDateTime;

@Component
@Profile("demo")
public class DemoDataSeeder implements CommandLineRunner {

    private final UserService userService;
    private final EventService eventService;
    private final TeamService teamService;
    private final RoundService roundService;
    private final PanelService panelService;
    private final ScoringService scoringService;

    public DemoDataSeeder(UserService userService,
                            EventService eventService,
                            TeamService teamService,
                            RoundService roundService,
                            PanelService panelService,
                            ScoringService scoringService) {
        this.userService = userService;
        this.eventService = eventService;
        this.teamService = teamService;
        this.roundService = roundService;
        this.panelService = panelService;
        this.scoringService = scoringService;
    }

    @Override
    public void run(String... args) {
        System.out.println(">>> Starting HackHub Demo Data Seeding <<<");

        // 1. Create 2 Organizers
        User org1 = userService.register(new RegisterDto("Sarah Connor", "org1@hackhub.dev", "Password123!"));
        User org2 = userService.register(new RegisterDto("John Doe", "org2@hackhub.dev", "Password123!"));

        // 2. Create 4 Judges
        User judge1 = userService.register(new RegisterDto("Dr. Alan Turing", "judge1@hackhub.dev", "Password123!"));
        User judge2 = userService.register(new RegisterDto("Ada Lovelace", "judge2@hackhub.dev", "Password123!"));
        User judge3 = userService.register(new RegisterDto("Grace Hopper", "judge3@hackhub.dev", "Password123!"));
        User judge4 = userService.register(new RegisterDto("Claude Shannon", "judge4@hackhub.dev", "Password123!"));

        // 3. Create 2 Volunteers
        User vol1 = userService.register(new RegisterDto("Linus Torvalds", "volunteer1@hackhub.dev", "Password123!"));
        User vol2 = userService.register(new RegisterDto("Margaret Hamilton", "volunteer2@hackhub.dev", "Password123!"));

        // 4. Create 12 Participants
        User[] participants = new User[12];
        for (int i = 0; i < 12; i++) {
            participants[i] = userService.register(new RegisterDto(
                    "Participant " + (i + 1),
                    "p" + (i + 1) + "@hackhub.dev",
                    "Password123!"
            ));
        }

        // 5. Create 2 Events
        Event event1 = eventService.createEvent(
                new EventCreateDto("AI Innovations Hackathon 2026",
                        "Build transformative generative AI and autonomous agent systems that solve high-impact industrial problems. Judged on technical depth, originality, and real-world execution."),
                org1.getId()
        );

        Event event2 = eventService.createEvent(
                new EventCreateDto("Sustainable Future Techathon",
                        "Harness IoT, cloud, and edge systems to build clean energy and sustainable urban technologies."),
                org2.getId()
        );

        // Add Judges and Volunteers to Event 1
        EventMember jm1 = eventService.addMember(event1.getId(), judge1.getEmail(), EventRole.JUDGE, org1.getId());
        EventMember jm2 = eventService.addMember(event1.getId(), judge2.getEmail(), EventRole.JUDGE, org1.getId());
        EventMember jm3 = eventService.addMember(event1.getId(), judge3.getEmail(), EventRole.JUDGE, org1.getId());
        EventMember jm4 = eventService.addMember(event1.getId(), judge4.getEmail(), EventRole.JUDGE, org1.getId());

        eventService.addMember(event1.getId(), vol1.getEmail(), EventRole.VOLUNTEER, org1.getId());
        eventService.addMember(event1.getId(), vol2.getEmail(), EventRole.VOLUNTEER, org1.getId());

        // Open registration on Event 1
        eventService.changeStatus(event1.getId(), EventStatus.REGISTRATION_OPEN, org1.getId());

        // 6. Register 6 Teams (with 12 participants total)
        Team team1 = teamService.registerTeam(event1.getId(), new TeamCreateDto(
                "Neural Matrix", "Autonomous Code Review Agent", "An agentic LLM system for automated security reviews and code fixes.",
                "https://github.com/hackhub-demo/neural-matrix", "Participant 1, Participant 2"
        ), participants[0].getId());

        Team team2 = teamService.registerTeam(event1.getId(), new TeamCreateDto(
                "Quantum Leap", "Decentralized Energy Grid", "Peer-to-peer micro-grid trading protocol with cryptographic verification.",
                "https://github.com/hackhub-demo/quantum-leap", "Participant 3, Participant 4"
        ), participants[2].getId());

        Team team3 = teamService.registerTeam(event1.getId(), new TeamCreateDto(
                "Cyber Sentinels", "Real-Time Fraud Prevention", "High-throughput streaming analytics pipeline detecting payment anomalies.",
                "https://github.com/hackhub-demo/cyber-sentinels", "Participant 5, Participant 6"
        ), participants[4].getId());

        Team team4 = teamService.registerTeam(event1.getId(), new TeamCreateDto(
                "Eco Pulse", "Smart Supply Chain Optimization", "Computer-vision enabled supply route optimization minimizing emissions.",
                "https://github.com/hackhub-demo/eco-pulse", "Participant 7, Participant 8"
        ), participants[6].getId());

        Team team5 = teamService.registerTeam(event1.getId(), new TeamCreateDto(
                "Data Forge", "Zero-Knowledge Health Records", "Private, verifiable patient record exchange utilizing zk-SNARK proofs.",
                "https://github.com/hackhub-demo/data-forge", "Participant 9, Participant 10"
        ), participants[8].getId());

        Team team6 = teamService.registerTeam(event1.getId(), new TeamCreateDto(
                "Shadow Rogue", "Plagiarized Wrapper Project", "A cloned UI wrapper project violating code of conduct.",
                "https://github.com/hackhub-demo/shadow-rogue", "Participant 11, Participant 12"
        ), participants[10].getId());

        // Check in some teams
        teamService.toggleCheckIn(event1.getId(), team1.getId(), vol1.getId());
        teamService.toggleCheckIn(event1.getId(), team2.getId(), vol1.getId());
        teamService.toggleCheckIn(event1.getId(), team3.getId(), vol2.getId());

        // Disqualify team 6
        teamService.disqualifyTeam(event1.getId(), team6.getId(), "Plagiarism detected: Direct clone of third-party copyrighted repository", org1.getId());

        // Move Event 1 to JUDGING
        eventService.changeStatus(event1.getId(), EventStatus.JUDGING, org1.getId());

        // 7. Create 2 Rounds on Event 1
        Round round1 = roundService.createRound(event1.getId(), new RoundCreateDto("Preliminary Round", 2), org1.getId());
        Round finalRound = roundService.createRound(event1.getId(), new RoundCreateDto("Grand Finals", 1), org1.getId());

        // Add Criteria for Round 1 (weights = 100%)
        Criterion c1 = roundService.addCriterion(event1.getId(), round1.getId(), new CriterionCreateDto("Technical Execution", 10, 40), org1.getId());
        Criterion c2 = roundService.addCriterion(event1.getId(), round1.getId(), new CriterionCreateDto("Originality & Innovation", 10, 30), org1.getId());
        Criterion c3 = roundService.addCriterion(event1.getId(), round1.getId(), new CriterionCreateDto("Impact & Feasibility", 10, 30), org1.getId());

        // Add Criteria for Grand Finals (weights = 100%)
        roundService.addCriterion(event1.getId(), finalRound.getId(), new CriterionCreateDto("Technical Depth", 10, 50), org1.getId());
        roundService.addCriterion(event1.getId(), finalRound.getId(), new CriterionCreateDto("Presentation & Polish", 10, 50), org1.getId());

        // Round 1: 2 panels (Panel Alpha & Panel Beta)
        Panel panelA = panelService.createPanel(event1.getId(), round1.getId(), "Panel Alpha", org1.getId());
        Panel panelB = panelService.createPanel(event1.getId(), round1.getId(), "Panel Beta", org1.getId());

        // Assign Judges to Panels
        panelService.assignJudgeToPanel(event1.getId(), round1.getId(), panelA.getId(), jm1.getId(), org1.getId());
        panelService.assignJudgeToPanel(event1.getId(), round1.getId(), panelA.getId(), jm2.getId(), org1.getId());

        panelService.assignJudgeToPanel(event1.getId(), round1.getId(), panelB.getId(), jm3.getId(), org1.getId());
        panelService.assignJudgeToPanel(event1.getId(), round1.getId(), panelB.getId(), jm4.getId(), org1.getId());

        // Assign Teams to Panels (auto-balance round-robin)
        panelService.autoBalanceTeams(event1.getId(), round1.getId(), org1.getId());

        // Final round has 1 panel (strictly enforced)
        panelService.createPanel(event1.getId(), finalRound.getId(), "Championship Stage", org1.getId());

        // Activate Round 1
        roundService.activateRound(event1.getId(), round1.getId(), org1.getId());

        // 8. Submit Some Scores in Round 1
        // Judge 1 scores Team 1
        scoringService.saveScore(event1.getId(), new ScoreSubmitDto(team1.getId(), c1.getId(), 9.0, "Outstanding architecture"), judge1.getId());
        scoringService.saveScore(event1.getId(), new ScoreSubmitDto(team1.getId(), c2.getId(), 8.5, "Very innovative solution"), judge1.getId());
        scoringService.saveScore(event1.getId(), new ScoreSubmitDto(team1.getId(), c3.getId(), 9.0, "High production readiness"), judge1.getId());

        // Judge 2 scores Team 1
        scoringService.saveScore(event1.getId(), new ScoreSubmitDto(team1.getId(), c1.getId(), 8.5, "Clean codebase"), judge2.getId());
        scoringService.saveScore(event1.getId(), new ScoreSubmitDto(team1.getId(), c2.getId(), 9.0, "Creative agent logic"), judge2.getId());
        scoringService.saveScore(event1.getId(), new ScoreSubmitDto(team1.getId(), c3.getId(), 8.0, "Solid impact"), judge2.getId());

        System.out.println(">>> Demo Data Seeding Completed Successfully! <<<");
    }
}
