package com.hackhub;

import com.hackhub.config.CustomUserDetails;
import com.hackhub.model.dto.*;
import com.hackhub.model.entity.*;
import com.hackhub.model.enums.EventRole;
import com.hackhub.model.enums.EventStatus;
import com.hackhub.repository.EventMemberRepository;
import com.hackhub.repository.UserRepository;
import com.hackhub.service.*;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.test.context.support.WithAnonymousUser;
import org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;

import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Transactional
class Step4SmokeAndRoutesTest {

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

    private User organizerUser;
    private User judgeUser;
    private User volunteerUser;
    private User participantUser;
    private User unauthorizedUser;

    private CustomUserDetails organizerDetails;
    private CustomUserDetails judgeDetails;
    private CustomUserDetails volunteerDetails;
    private CustomUserDetails participantDetails;
    private CustomUserDetails unauthorizedDetails;

    private Event event;
    private Team team;

    @BeforeEach
    void setUp() {
        organizerUser = userService.register(new RegisterDto("Organizer 4", "org4@test.com", "Password123!"));
        judgeUser = userService.register(new RegisterDto("Judge 4", "judge4@test.com", "Password123!"));
        volunteerUser = userService.register(new RegisterDto("Volunteer 4", "vol4@test.com", "Password123!"));
        participantUser = userService.register(new RegisterDto("Participant 4", "part4@test.com", "Password123!"));
        unauthorizedUser = userService.register(new RegisterDto("Stranger 4", "stranger4@test.com", "Password123!"));

        organizerDetails = new CustomUserDetails(organizerUser);
        judgeDetails = new CustomUserDetails(judgeUser);
        volunteerDetails = new CustomUserDetails(volunteerUser);
        participantDetails = new CustomUserDetails(participantUser);
        unauthorizedDetails = new CustomUserDetails(unauthorizedUser);

        event = eventService.createEvent(new EventCreateDto("Smoke Hackathon", "A smoke test hackathon"), organizerUser.getId());
        eventService.addMember(event.getId(), judgeUser.getEmail(), EventRole.JUDGE, organizerUser.getId());
        eventService.addMember(event.getId(), volunteerUser.getEmail(), EventRole.VOLUNTEER, organizerUser.getId());

        eventService.changeStatus(event.getId(), EventStatus.REGISTRATION_OPEN, organizerUser.getId());

        team = teamService.registerTeam(event.getId(),
                new TeamCreateDto("Smoke Team", "Smoke Project", "Description", "https://github.com/smoke/project", "Alice, Bob"),
                participantUser.getId());
    }

    @Test
    @DisplayName("Public routes render 200 for anonymous users")
    @WithAnonymousUser
    void testPublicRoutesAnonymous() throws Exception {
        mockMvc.perform(get("/"))
                .andExpect(status().isOk())
                .andExpect(view().name("index"));

        mockMvc.perform(get("/login"))
                .andExpect(status().isOk())
                .andExpect(view().name("auth/login"));

        mockMvc.perform(get("/register"))
                .andExpect(status().isOk())
                .andExpect(view().name("auth/register"));

        mockMvc.perform(get("/events/{id}", event.getId()))
                .andExpect(status().isOk())
                .andExpect(view().name("events/detail"));

        mockMvc.perform(get("/events/{id}/teams/{teamId}", event.getId(), team.getId()))
                .andExpect(status().isOk())
                .andExpect(view().name("teams/detail"));

        mockMvc.perform(get("/error/403"))
                .andExpect(status().isOk())
                .andExpect(view().name("error/403"));

        mockMvc.perform(get("/error/404"))
                .andExpect(status().isOk())
                .andExpect(view().name("error/404"));

        mockMvc.perform(get("/error/500"))
                .andExpect(status().isOk())
                .andExpect(view().name("error/500"));
    }

    @Test
    @DisplayName("Protected routes redirect anonymous users to login")
    @WithAnonymousUser
    void testProtectedRoutesRequireLogin() throws Exception {
        mockMvc.perform(get("/my-events"))
                .andExpect(status().is3xxRedirection());

        mockMvc.perform(get("/events/new"))
                .andExpect(status().is3xxRedirection());

        mockMvc.perform(get("/events/{id}/manage", event.getId()))
                .andExpect(status().is3xxRedirection());
    }

    @Test
    @DisplayName("Authenticated user can view dashboard, create event, and register team")
    void testAuthenticatedUserRoutes() throws Exception {
        mockMvc.perform(get("/my-events").with(user(participantDetails)))
                .andExpect(status().isOk())
                .andExpect(view().name("events/my-events"));

        mockMvc.perform(get("/events/new").with(user(participantDetails)))
                .andExpect(status().isOk())
                .andExpect(view().name("events/create"));

        mockMvc.perform(get("/events/{id}/teams/new", event.getId()).with(user(unauthorizedDetails)))
                .andExpect(status().isOk())
                .andExpect(view().name("teams/register"));

        // Team creator can access edit page before judging
        mockMvc.perform(get("/events/{id}/teams/{teamId}/edit", event.getId(), team.getId()).with(user(participantDetails)))
                .andExpect(status().isOk())
                .andExpect(view().name("teams/edit"));
    }

    @Test
    @DisplayName("Organizer routes render 200 for ORGANIZER and 403 for non-organizers")
    void testOrganizerRoleScopedRoutes() throws Exception {
        // Organizer can access edit event and manage event
        mockMvc.perform(get("/events/{id}/edit", event.getId()).with(user(organizerDetails)))
                .andExpect(status().isOk())
                .andExpect(view().name("events/edit"));

        mockMvc.perform(get("/events/{id}/manage", event.getId()).with(user(organizerDetails)))
                .andExpect(status().isOk())
                .andExpect(view().name("events/manage"));

        // Unauthorized user receives 403
        mockMvc.perform(get("/events/{id}/edit", event.getId()).with(user(unauthorizedDetails)))
                .andExpect(status().isForbidden());

        mockMvc.perform(get("/events/{id}/manage", event.getId()).with(user(unauthorizedDetails)))
                .andExpect(status().isForbidden());
    }

    @Test
    @DisplayName("Judge workspace renders 200 for JUDGE and 403 for others")
    void testJudgeWorkspaceRoute() throws Exception {
        // Judge can access workspace
        mockMvc.perform(get("/events/{id}/judge", event.getId()).with(user(judgeDetails)))
                .andExpect(status().isOk())
                .andExpect(view().name("judge/workspace"));

        // Participant / unauthorized user receives 403
        mockMvc.perform(get("/events/{id}/judge", event.getId()).with(user(participantDetails)))
                .andExpect(status().isForbidden());

        mockMvc.perform(get("/events/{id}/judge", event.getId()).with(user(unauthorizedDetails)))
                .andExpect(status().isForbidden());
    }

    @Test
    @DisplayName("Volunteer schedule renders 200 for VOLUNTEER and ORGANIZER, 403 for others")
    void testVolunteerScheduleRoute() throws Exception {
        // Volunteer can access
        mockMvc.perform(get("/events/{id}/volunteer", event.getId()).with(user(volunteerDetails)))
                .andExpect(status().isOk())
                .andExpect(view().name("volunteer/schedule"));

        // Organizer can also access
        mockMvc.perform(get("/events/{id}/volunteer", event.getId()).with(user(organizerDetails)))
                .andExpect(status().isOk())
                .andExpect(view().name("volunteer/schedule"));

        // Participant receives 403
        mockMvc.perform(get("/events/{id}/volunteer", event.getId()).with(user(participantDetails)))
                .andExpect(status().isForbidden());
    }

    @Test
    @DisplayName("Leaderboard route renders for organizer during JUDGING and for everyone after COMPLETED")
    void testLeaderboardRoute() throws Exception {
        eventService.changeStatus(event.getId(), EventStatus.JUDGING, organizerUser.getId());

        // Organizer can view live leaderboard during judging
        mockMvc.perform(get("/events/{id}/leaderboard", event.getId()).with(user(organizerDetails)))
                .andExpect(status().isOk())
                .andExpect(view().name("events/leaderboard"));

        // Participant receives 403 during judging
        mockMvc.perform(get("/events/{id}/leaderboard", event.getId()).with(user(participantDetails)))
                .andExpect(status().isForbidden());

        // Complete event
        eventService.changeStatus(event.getId(), EventStatus.COMPLETED, organizerUser.getId());

        // Publicly viewable now
        mockMvc.perform(get("/events/{id}/leaderboard", event.getId()))
                .andExpect(status().isOk())
                .andExpect(view().name("events/leaderboard"));
    }
}
