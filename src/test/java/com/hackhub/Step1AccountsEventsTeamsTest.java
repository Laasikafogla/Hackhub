package com.hackhub;

import com.hackhub.exception.BusinessRuleViolationException;
import com.hackhub.exception.UnauthorizedException;
import com.hackhub.model.dto.EventCreateDto;
import com.hackhub.model.dto.RegisterDto;
import com.hackhub.model.dto.TeamCreateDto;
import com.hackhub.model.dto.TeamUpdateDto;
import com.hackhub.model.entity.Event;
import com.hackhub.model.entity.EventMember;
import com.hackhub.model.entity.Team;
import com.hackhub.model.entity.User;
import com.hackhub.model.enums.EventRole;
import com.hackhub.model.enums.EventStatus;
import com.hackhub.repository.EventMemberRepository;
import com.hackhub.repository.EventRepository;
import com.hackhub.repository.TeamRepository;
import com.hackhub.repository.UserRepository;
import com.hackhub.service.EventService;
import com.hackhub.service.TeamService;
import com.hackhub.service.UserService;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.transaction.annotation.Transactional;

import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;

@SpringBootTest
@ActiveProfiles("test")
@Transactional
class Step1AccountsEventsTeamsTest {

    @Autowired
    private UserService userService;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private PasswordEncoder passwordEncoder;

    @Autowired
    private EventService eventService;

    @Autowired
    private EventRepository eventRepository;

    @Autowired
    private EventMemberRepository eventMemberRepository;

    @Autowired
    private TeamService teamService;

    @Autowired
    private TeamRepository teamRepository;

    @Test
    @DisplayName("User registration hashes password with BCrypt and persists in database")
    void testUserRegistrationAndBCrypt() {
        RegisterDto dto = new RegisterDto("Alice Smith", "alice@test.com", "Password123!");
        User user = userService.register(dto);

        assertNotNull(user.getId());
        assertEquals("alice@test.com", user.getEmail());
        assertTrue(user.getPasswordHash().startsWith("$2a$") || user.getPasswordHash().startsWith("$2b$"));
        assertTrue(passwordEncoder.matches("Password123!", user.getPasswordHash()));

        // Data persists in the repository layer
        Optional<User> found = userRepository.findByEmail("alice@test.com");
        assertTrue(found.isPresent());
        assertEquals("Alice Smith", found.get().getName());

        // Duplicate email registration rejected
        assertThrows(BusinessRuleViolationException.class, () -> userService.register(dto));
    }

    @Test
    @DisplayName("Event creation makes creator ORGANIZER; illegal status transitions are rejected")
    void testEventLifecycleAndTransitions() {
        User organizer = userService.register(new RegisterDto("Bob Organizer", "bob@test.com", "Secret123!"));
        EventCreateDto createDto = new EventCreateDto("Hack Winter 2026", "A winter hackathon");

        Event event = eventService.createEvent(createDto, organizer.getId());
        assertNotNull(event.getId());
        assertEquals(EventStatus.DRAFT, event.getStatus());

        // Check creator is assigned ORGANIZER role
        Optional<EventMember> memberOpt = eventMemberRepository.findByEventIdAndUserId(event.getId(), organizer.getId());
        assertTrue(memberOpt.isPresent());
        assertEquals(EventRole.ORGANIZER, memberOpt.get().getRole());

        // Illegal jump: DRAFT -> JUDGING must fail
        assertThrows(BusinessRuleViolationException.class, () ->
                eventService.changeStatus(event.getId(), EventStatus.JUDGING, organizer.getId()));

        // Illegal jump: DRAFT -> COMPLETED must fail
        assertThrows(BusinessRuleViolationException.class, () ->
                eventService.changeStatus(event.getId(), EventStatus.COMPLETED, organizer.getId()));

        // Valid transition: DRAFT -> REGISTRATION_OPEN
        Event openEvent = eventService.changeStatus(event.getId(), EventStatus.REGISTRATION_OPEN, organizer.getId());
        assertEquals(EventStatus.REGISTRATION_OPEN, openEvent.getStatus());

        // Illegal jump: REGISTRATION_OPEN -> COMPLETED must fail
        assertThrows(BusinessRuleViolationException.class, () ->
                eventService.changeStatus(event.getId(), EventStatus.COMPLETED, organizer.getId()));

        // Valid transition: REGISTRATION_OPEN -> JUDGING
        Event judgingEvent = eventService.changeStatus(event.getId(), EventStatus.JUDGING, organizer.getId());
        assertEquals(EventStatus.JUDGING, judgingEvent.getStatus());

        // Illegal transition: JUDGING -> REGISTRATION_OPEN (backward) must fail
        assertThrows(BusinessRuleViolationException.class, () ->
                eventService.changeStatus(event.getId(), EventStatus.REGISTRATION_OPEN, organizer.getId()));

        // Valid transition: JUDGING -> COMPLETED
        Event completedEvent = eventService.changeStatus(event.getId(), EventStatus.COMPLETED, organizer.getId());
        assertEquals(EventStatus.COMPLETED, completedEvent.getStatus());

        // COMPLETED cannot transition further
        assertThrows(BusinessRuleViolationException.class, () ->
                eventService.changeStatus(event.getId(), EventStatus.DRAFT, organizer.getId()));
    }

    @Test
    @DisplayName("Event isolation: Organizer A cannot update Organizer B's event")
    void testEventIsolation() {
        User organizerA = userService.register(new RegisterDto("Org A", "orga@test.com", "Password123!"));
        User organizerB = userService.register(new RegisterDto("Org B", "orgb@test.com", "Password123!"));

        Event eventA = eventService.createEvent(new EventCreateDto("Event A", "Description A"), organizerA.getId());

        // Organizer B attempts to edit Organizer A's event
        assertThrows(UnauthorizedException.class, () ->
                eventService.updateEvent(eventA.getId(), new EventCreateDto("Hacked Event", "Malicious desc"), organizerB.getId()));

        // Organizer B attempts to change status of Organizer A's event
        assertThrows(UnauthorizedException.class, () ->
                eventService.changeStatus(eventA.getId(), EventStatus.REGISTRATION_OPEN, organizerB.getId()));
    }

    @Test
    @DisplayName("Teams cannot register outside REGISTRATION_OPEN; non-http(s) URLs rejected; team unique per event")
    void testTeamRegistrationRules() {
        User organizer = userService.register(new RegisterDto("Org", "org_team@test.com", "Password123!"));
        User participant1 = userService.register(new RegisterDto("Part 1", "part1@test.com", "Password123!"));
        User participant2 = userService.register(new RegisterDto("Part 2", "part2@test.com", "Password123!"));

        Event event = eventService.createEvent(new EventCreateDto("Hackathon 2026", "Desc"), organizer.getId());

        // Cannot register while in DRAFT
        TeamCreateDto teamDto = new TeamCreateDto("Alpha Team", "AI Helper", "Project desc", "https://github.com/alice/project", "Alice, Bob");
        assertThrows(BusinessRuleViolationException.class, () ->
                teamService.registerTeam(event.getId(), teamDto, participant1.getId()));

        // Move to REGISTRATION_OPEN
        eventService.changeStatus(event.getId(), EventStatus.REGISTRATION_OPEN, organizer.getId());

        // Non-http(s) URLs rejected
        TeamCreateDto badUrlDto = new TeamCreateDto("Bad URL Team", "Project", "Desc", "ftp://github.com/bad/repo", "Alice");
        assertThrows(BusinessRuleViolationException.class, () ->
                teamService.registerTeam(event.getId(), badUrlDto, participant1.getId()));

        TeamCreateDto plainTextUrlDto = new TeamCreateDto("Bad URL Team 2", "Project", "Desc", "git@github.com:bad/repo.git", "Alice");
        assertThrows(BusinessRuleViolationException.class, () ->
                teamService.registerTeam(event.getId(), plainTextUrlDto, participant1.getId()));

        // Valid registration succeeds
        Team team1 = teamService.registerTeam(event.getId(), teamDto, participant1.getId());
        assertNotNull(team1.getId());
        assertEquals("Alpha Team", team1.getName());
        assertEquals(2, team1.getMembers().size());

        // Same participant cannot register second team in same event
        TeamCreateDto duplicateParticipantDto = new TeamCreateDto("Beta Team", "Another Project", "Desc", "https://github.com/alice/two", "Alice");
        assertThrows(BusinessRuleViolationException.class, () ->
                teamService.registerTeam(event.getId(), duplicateParticipantDto, participant1.getId()));

        // Different participant cannot use same team name in same event
        TeamCreateDto duplicateNameDto = new TeamCreateDto("Alpha Team", "Different Project", "Desc", "https://github.com/part2/project", "Charlie");
        assertThrows(BusinessRuleViolationException.class, () ->
                teamService.registerTeam(event.getId(), duplicateNameDto, participant2.getId()));

        // Different participant with unique name succeeds
        TeamCreateDto validTeam2Dto = new TeamCreateDto("Beta Team", "Unique Project", "Desc", "http://github.com/part2/project", "Charlie");
        Team team2 = teamService.registerTeam(event.getId(), validTeam2Dto, participant2.getId());
        assertNotNull(team2.getId());

        // Creator can edit team before JUDGING starts
        TeamUpdateDto updateDto = new TeamUpdateDto("Alpha Team Renamed", "Updated Title", "Updated Desc", "https://github.com/alice/updated", "Alice, Bob, David");
        Team updatedTeam = teamService.updateTeam(event.getId(), team1.getId(), updateDto, participant1.getId());
        assertEquals("Alpha Team Renamed", updatedTeam.getName());
        assertEquals(3, updatedTeam.getMembers().size());

        // Move to JUDGING: teams lock when JUDGING starts
        eventService.changeStatus(event.getId(), EventStatus.JUDGING, organizer.getId());

        // Editing locked team throws exception
        assertThrows(BusinessRuleViolationException.class, () ->
                teamService.updateTeam(event.getId(), team1.getId(), updateDto, participant1.getId()));

        // Registering new team in JUDGING throws exception
        User participant3 = userService.register(new RegisterDto("Part 3", "part3@test.com", "Password123!"));
        TeamCreateDto lateTeamDto = new TeamCreateDto("Late Team", "Late", "Desc", "https://github.com/late", "Late");
        assertThrows(BusinessRuleViolationException.class, () ->
                teamService.registerTeam(event.getId(), lateTeamDto, participant3.getId()));
    }

    @Test
    @DisplayName("Judge or Volunteer cannot also participate in a team for the same event")
    void testRoleExclusivity() {
        User organizer = userService.register(new RegisterDto("Org", "org_excl@test.com", "Password123!"));
        User judgeUser = userService.register(new RegisterDto("Judge 1", "judge1@test.com", "Password123!"));

        Event event = eventService.createEvent(new EventCreateDto("Hackathon Excl", "Desc"), organizer.getId());
        eventService.addMember(event.getId(), "judge1@test.com", EventRole.JUDGE, organizer.getId());

        eventService.changeStatus(event.getId(), EventStatus.REGISTRATION_OPEN, organizer.getId());

        TeamCreateDto teamDto = new TeamCreateDto("Judge Team", "Project", "Desc", "https://github.com/judge", "Judge 1");
        assertThrows(BusinessRuleViolationException.class, () ->
                teamService.registerTeam(event.getId(), teamDto, judgeUser.getId()));
    }
}
