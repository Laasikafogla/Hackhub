package com.hackhub;

import com.hackhub.config.CustomUserDetails;
import com.hackhub.model.dto.*;
import com.hackhub.model.entity.*;
import com.hackhub.model.enums.EventRole;
import com.hackhub.model.enums.EventStatus;
import com.hackhub.repository.EventRepository;
import com.hackhub.repository.TeamRepository;
import com.hackhub.repository.UserRepository;
import com.hackhub.service.*;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;

import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

// NOTICE: Intentionally NOT annotated with @Transactional to test real web transaction boundaries!
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class NonTransactionalSmokeTest {

    @Autowired
    private MockMvc mockMvc;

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
    private RoundResultService roundResultService;

    @Autowired
    private UserRepository userRepository;
    @Autowired
    private EventRepository eventRepository;
    @Autowired
    private TeamRepository teamRepository;

    private CustomUserDetails orgDetails;
    private CustomUserDetails judgeDetails;
    private CustomUserDetails volDetails;
    private CustomUserDetails partDetails;

    private Long eventId;
    private Long teamId;

    @BeforeEach
    void setUp() {
        String ts = String.valueOf(System.currentTimeMillis());
        User org = userService.register(new RegisterDto("Org " + ts, "org_" + ts + "@test.com", "Password123!"));
        User judge = userService.register(new RegisterDto("Judge " + ts, "judge_" + ts + "@test.com", "Password123!"));
        User vol = userService.register(new RegisterDto("Vol " + ts, "vol_" + ts + "@test.com", "Password123!"));
        User part = userService.register(new RegisterDto("Part " + ts, "part_" + ts + "@test.com", "Password123!"));

        orgDetails = new CustomUserDetails(org);
        judgeDetails = new CustomUserDetails(judge);
        volDetails = new CustomUserDetails(vol);
        partDetails = new CustomUserDetails(part);

        Event ev = eventService.createEvent(new EventCreateDto("NonTrans Hackathon " + ts, "Description for testing"), org.getId());
        eventId = ev.getId();

        eventService.addMember(eventId, judge.getEmail(), EventRole.JUDGE, org.getId());
        eventService.addMember(eventId, vol.getEmail(), EventRole.VOLUNTEER, org.getId());

        eventService.changeStatus(eventId, EventStatus.REGISTRATION_OPEN, org.getId());

        Team t = teamService.registerTeam(eventId, new TeamCreateDto(
                "Team " + ts, "Project " + ts, "Desc", "https://github.com/test/repo", "Member A, Member B"
        ), part.getId());
        teamId = t.getId();
    }

    @Test
    @DisplayName("Verify real rendering of landing page, event detail, and manage page without LazyInitializationException")
    void testRealWebRendering() throws Exception {
        // Landing page with events listed
        mockMvc.perform(get("/"))
                .andExpect(status().isOk())
                .andExpect(view().name("index"))
                .andExpect(content().string(org.hamcrest.Matchers.containsString("hackhub.css")))
                .andExpect(content().string(org.hamcrest.Matchers.containsString("Plus+Jakarta+Sans")));

        // Event detail
        mockMvc.perform(get("/events/{id}", eventId))
                .andExpect(status().isOk())
                .andExpect(view().name("events/detail"));

        // Team detail
        mockMvc.perform(get("/events/{id}/teams/{teamId}", eventId, teamId))
                .andExpect(status().isOk())
                .andExpect(view().name("teams/detail"));

        // Manage event (Organizer)
        mockMvc.perform(get("/events/{id}/manage", eventId).with(user(orgDetails)))
                .andExpect(status().isOk())
                .andExpect(view().name("events/manage"));

        // My events
        mockMvc.perform(get("/my-events").with(user(partDetails)))
                .andExpect(status().isOk())
                .andExpect(view().name("events/my-events"));
    }
}
