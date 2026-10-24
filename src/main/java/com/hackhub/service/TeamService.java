package com.hackhub.service;

import com.hackhub.exception.BusinessRuleViolationException;
import com.hackhub.exception.ResourceNotFoundException;
import com.hackhub.exception.UnauthorizedException;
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
import com.hackhub.repository.TeamMemberRepository;
import com.hackhub.repository.TeamRepository;
import com.hackhub.repository.UserRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Optional;

@Service
public class TeamService {

    private final TeamRepository teamRepository;
    private final TeamMemberRepository teamMemberRepository;
    private final EventRepository eventRepository;
    private final EventMemberRepository eventMemberRepository;
    private final UserRepository userRepository;

    public TeamService(TeamRepository teamRepository,
                       TeamMemberRepository teamMemberRepository,
                       EventRepository eventRepository,
                       EventMemberRepository eventMemberRepository,
                       UserRepository userRepository) {
        this.teamRepository = teamRepository;
        this.teamMemberRepository = teamMemberRepository;
        this.eventRepository = eventRepository;
        this.eventMemberRepository = eventMemberRepository;
        this.userRepository = userRepository;
    }

    private void validateRepoUrl(String repoUrl) {
        if (repoUrl == null || (!repoUrl.startsWith("http://") && !repoUrl.startsWith("https://"))) {
            throw new BusinessRuleViolationException("Repository URL must begin with http:// or https://");
        }
    }

    @Transactional
    public Team registerTeam(Long eventId, TeamCreateDto dto, Long currentUserId) {
        Event event = eventRepository.findById(eventId)
                .orElseThrow(() -> new ResourceNotFoundException("Event not found with id: " + eventId));

        if (event.getStatus() != EventStatus.REGISTRATION_OPEN) {
            throw new BusinessRuleViolationException("Teams can register only when registration is OPEN (current status: " + event.getStatus() + ")");
        }

        validateRepoUrl(dto.getRepoUrl());

        User user = userRepository.findById(currentUserId)
                .orElseThrow(() -> new ResourceNotFoundException("User not found: " + currentUserId));

        // Check if user has an existing role in this event
        Optional<EventMember> existingMember = eventMemberRepository.findByEventIdAndUserId(eventId, currentUserId);
        if (existingMember.isPresent()) {
            EventRole role = existingMember.get().getRole();
            if (role == EventRole.JUDGE || role == EventRole.VOLUNTEER) {
                throw new BusinessRuleViolationException(
                        "A user cannot participate in a team while registered as a " + role + " in this event."
                );
            }
        }

        // Check if user already created a team for this event
        if (teamRepository.existsByEventIdAndCreatedById(eventId, currentUserId)) {
            throw new BusinessRuleViolationException("You have already registered a team for this event. Only one team per participant is allowed.");
        }

        // Check team name uniqueness per event
        if (teamRepository.existsByEventIdAndName(eventId, dto.getName().trim())) {
            throw new BusinessRuleViolationException("A team with the name '" + dto.getName().trim() + "' already exists in this event.");
        }

        Team team = new Team(
                event,
                dto.getName().trim(),
                dto.getProjectTitle().trim(),
                dto.getDescription().trim(),
                dto.getRepoUrl().trim(),
                user
        );

        List<String> memberNames = dto.getParsedMemberNames();
        if (memberNames.isEmpty()) {
            throw new BusinessRuleViolationException("At least one team member name is required.");
        }
        for (String mName : memberNames) {
            team.addMember(mName);
        }

        Team savedTeam = teamRepository.save(team);

        // Record as PARTICIPANT if not already an EventMember
        if (existingMember.isEmpty()) {
            EventMember participantMember = new EventMember(event, user, EventRole.PARTICIPANT);
            eventMemberRepository.save(participantMember);
        }

        return savedTeam;
    }

    @Transactional
    public Team updateTeam(Long eventId, Long teamId, TeamUpdateDto dto, Long currentUserId) {
        Team team = teamRepository.findById(teamId)
                .orElseThrow(() -> new ResourceNotFoundException("Team not found with id: " + teamId));

        if (!team.getEvent().getId().equals(eventId)) {
            throw new UnauthorizedException("Team does not belong to this event");
        }

        Event event = team.getEvent();
        if (event.getStatus() == EventStatus.JUDGING || event.getStatus() == EventStatus.COMPLETED) {
            throw new BusinessRuleViolationException("Teams cannot be edited once judging has started or the event is completed.");
        }

        // Verify creator or event organizer
        boolean isCreator = team.getCreatedBy().getId().equals(currentUserId);
        boolean isOrganizer = eventMemberRepository.findByEventIdAndUserId(eventId, currentUserId)
                .map(m -> m.getRole() == EventRole.ORGANIZER)
                .orElse(false);

        if (!isCreator && !isOrganizer) {
            throw new UnauthorizedException("You are not authorized to edit this team");
        }

        validateRepoUrl(dto.getRepoUrl());

        // Check name uniqueness if changed
        if (!team.getName().equalsIgnoreCase(dto.getName().trim())) {
            if (teamRepository.existsByEventIdAndName(eventId, dto.getName().trim())) {
                throw new BusinessRuleViolationException("A team with the name '" + dto.getName().trim() + "' already exists in this event.");
            }
        }

        team.setName(dto.getName().trim());
        team.setProjectTitle(dto.getProjectTitle().trim());
        team.setDescription(dto.getDescription().trim());
        team.setRepoUrl(dto.getRepoUrl().trim());

        List<String> memberNames = dto.getParsedMemberNames();
        if (memberNames.isEmpty()) {
            throw new BusinessRuleViolationException("At least one team member name is required.");
        }

        team.getMembers().clear();
        for (String mName : memberNames) {
            team.addMember(mName);
        }

        return teamRepository.save(team);
    }

    @Transactional(readOnly = true)
    public Team getTeamById(Long teamId) {
        return teamRepository.findById(teamId)
                .orElseThrow(() -> new ResourceNotFoundException("Team not found with id: " + teamId));
    }

    @Transactional(readOnly = true)
    public List<Team> getTeamsForEvent(Long eventId) {
        return teamRepository.findByEventIdOrderByCreatedAtAsc(eventId);
    }

    @Transactional
    public Team disqualifyTeam(Long eventId, Long teamId, String reason, Long currentUserId) {
        EventMember member = eventMemberRepository.findByEventIdAndUserId(eventId, currentUserId)
                .orElseThrow(() -> new UnauthorizedException("You are not authorized to manage this event"));
        if (member.getRole() != EventRole.ORGANIZER) {
            throw new UnauthorizedException("Only event organizers can disqualify teams");
        }

        Team team = getTeamById(teamId);
        if (!team.getEvent().getId().equals(eventId)) {
            throw new UnauthorizedException("Team does not belong to this event");
        }

        if (team.getEvent().getStatus() == EventStatus.COMPLETED) {
            throw new BusinessRuleViolationException("Cannot change team disqualification status on a completed event");
        }

        if (reason == null || reason.trim().isEmpty()) {
            throw new BusinessRuleViolationException("A reason is required to disqualify a team");
        }

        team.setDisqualified(true);
        team.setDisqualifyReason(reason.trim());
        return teamRepository.save(team);
    }

    @Transactional
    public Team reinstateTeam(Long eventId, Long teamId, Long currentUserId) {
        EventMember member = eventMemberRepository.findByEventIdAndUserId(eventId, currentUserId)
                .orElseThrow(() -> new UnauthorizedException("You are not authorized to manage this event"));
        if (member.getRole() != EventRole.ORGANIZER) {
            throw new UnauthorizedException("Only event organizers can reinstate teams");
        }

        Team team = getTeamById(teamId);
        if (!team.getEvent().getId().equals(eventId)) {
            throw new UnauthorizedException("Team does not belong to this event");
        }

        if (team.getEvent().getStatus() == EventStatus.COMPLETED) {
            throw new BusinessRuleViolationException("Cannot change team disqualification status on a completed event");
        }

        team.setDisqualified(false);
        team.setDisqualifyReason(null);
        return teamRepository.save(team);
    }

    @Transactional
    public boolean toggleCheckIn(Long eventId, Long teamId, Long currentUserId) {
        EventMember member = eventMemberRepository.findByEventIdAndUserId(eventId, currentUserId)
                .orElseThrow(() -> new UnauthorizedException("You do not have a role in this event"));
        if (member.getRole() != EventRole.VOLUNTEER && member.getRole() != EventRole.ORGANIZER) {
            throw new UnauthorizedException("Only volunteers and organizers can toggle team check-in");
        }

        Team team = getTeamById(teamId);
        if (!team.getEvent().getId().equals(eventId)) {
            throw new UnauthorizedException("Team does not belong to this event");
        }

        team.setCheckedIn(!team.isCheckedIn());
        teamRepository.save(team);
        return team.isCheckedIn();
    }
}
