package com.hackhub;

import com.hackhub.model.entity.*;
import com.hackhub.model.enums.EventRole;
import com.hackhub.model.enums.EventStatus;
import com.hackhub.repository.*;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

@SpringBootTest(properties = "spring.datasource.url=jdbc:h2:mem:hackhubdemotest;DB_CLOSE_DELAY=-1;DB_CLOSE_ON_EXIT=FALSE")
@ActiveProfiles("demo")
@Transactional
class DemoDataSeederTest {

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private EventRepository eventRepository;

    @Autowired
    private EventMemberRepository eventMemberRepository;

    @Autowired
    private TeamRepository teamRepository;

    @Autowired
    private RoundRepository roundRepository;

    @Autowired
    private PanelRepository panelRepository;

    @Autowired
    private CriterionRepository criterionRepository;

    @Autowired
    private ScoreRepository scoreRepository;

    @Test
    @DisplayName("Demo profile seeds required accounts, events, teams, rounds, panels, criteria, and scores")
    void testDemoSeedVerification() {
        // 2 Organizers
        assertTrue(userRepository.findByEmail("org1@hackhub.dev").isPresent());
        assertTrue(userRepository.findByEmail("org2@hackhub.dev").isPresent());

        // 4 Judges
        assertTrue(userRepository.findByEmail("judge1@hackhub.dev").isPresent());
        assertTrue(userRepository.findByEmail("judge2@hackhub.dev").isPresent());
        assertTrue(userRepository.findByEmail("judge3@hackhub.dev").isPresent());
        assertTrue(userRepository.findByEmail("judge4@hackhub.dev").isPresent());

        // 2 Volunteers
        assertTrue(userRepository.findByEmail("volunteer1@hackhub.dev").isPresent());
        assertTrue(userRepository.findByEmail("volunteer2@hackhub.dev").isPresent());

        // 12 Participants (p1..p12)
        for (int i = 1; i <= 12; i++) {
            assertTrue(userRepository.findByEmail("p" + i + "@hackhub.dev").isPresent());
        }

        // 2 Events
        List<Event> events = eventRepository.findAll();
        assertTrue(events.size() >= 2);

        Event event1 = events.stream()
                .filter(e -> e.getTitle().contains("AI Innovations"))
                .findFirst().orElseThrow();
        assertEquals(EventStatus.JUDGING, event1.getStatus());

        // 6 Teams in event 1
        List<Team> teams = teamRepository.findByEventIdOrderByCreatedAtAsc(event1.getId());
        assertEquals(6, teams.size());

        // One disqualified team
        long disqCount = teams.stream().filter(Team::isDisqualified).count();
        assertEquals(1, disqCount);
        Team disqTeam = teams.stream().filter(Team::isDisqualified).findFirst().orElseThrow();
        assertNotNull(disqTeam.getDisqualifyReason());
        assertTrue(disqTeam.getDisqualifyReason().contains("Plagiarism"));

        // 2 Rounds in event 1
        List<Round> rounds = roundRepository.findByEventIdOrderByNumberAsc(event1.getId());
        assertEquals(2, rounds.size());

        Round round1 = rounds.get(0);
        Round finalRound = rounds.get(1);

        // Round 1 has 2 panels
        List<Panel> r1Panels = panelRepository.findByRoundId(round1.getId());
        assertEquals(2, r1Panels.size());

        // Final round has exactly 1 panel
        List<Panel> finalPanels = panelRepository.findByRoundId(finalRound.getId());
        assertEquals(1, finalPanels.size());

        // Criteria weights per round sum to 100
        List<Criterion> r1Criteria = criterionRepository.findByRoundId(round1.getId());
        assertEquals(100, r1Criteria.stream().mapToInt(Criterion::getWeight).sum());

        List<Criterion> finalCriteria = criterionRepository.findByRoundId(finalRound.getId());
        assertEquals(100, finalCriteria.stream().mapToInt(Criterion::getWeight).sum());

        // Some scores exist in round 1
        assertTrue(scoreRepository.existsByRoundId(round1.getId()));
    }
}
