package com.hackhub.service;

import com.hackhub.exception.BusinessRuleViolationException;
import com.hackhub.exception.ResourceNotFoundException;
import com.hackhub.exception.UnauthorizedException;
import com.hackhub.model.dto.EventCreateDto;
import com.hackhub.model.entity.Event;
import com.hackhub.model.entity.EventMember;
import com.hackhub.model.entity.User;
import com.hackhub.model.enums.EventRole;
import com.hackhub.model.enums.EventStatus;
import com.hackhub.repository.EventMemberRepository;
import com.hackhub.repository.EventRepository;
import com.hackhub.repository.UserRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Optional;

@Service
public class EventService {

    private final EventRepository eventRepository;
    private final EventMemberRepository eventMemberRepository;
    private final UserRepository userRepository;

    public EventService(EventRepository eventRepository,
                        EventMemberRepository eventMemberRepository,
                        UserRepository userRepository) {
        this.eventRepository = eventRepository;
        this.eventMemberRepository = eventMemberRepository;
        this.userRepository = userRepository;
    }

    @Transactional
    public Event createEvent(EventCreateDto dto, Long currentUserId) {
        User user = userRepository.findById(currentUserId)
                .orElseThrow(() -> new ResourceNotFoundException("User not found: " + currentUserId));

        Event event = new Event(dto.getTitle().trim(), dto.getDescription().trim(), user);
        Event savedEvent = eventRepository.save(event);

        EventMember organizerMember = new EventMember(savedEvent, user, EventRole.ORGANIZER);
        eventMemberRepository.save(organizerMember);

        return savedEvent;
    }

    @Transactional
    public Event updateEvent(Long eventId, EventCreateDto dto, Long currentUserId) {
        Event event = getEventScoped(eventId, currentUserId, true);

        if (event.getStatus() == EventStatus.COMPLETED) {
            throw new BusinessRuleViolationException("Cannot edit a completed event");
        }

        event.setTitle(dto.getTitle().trim());
        event.setDescription(dto.getDescription().trim());
        return eventRepository.save(event);
    }

    @Transactional
    public Event changeStatus(Long eventId, EventStatus newStatus, Long currentUserId) {
        Event event = getEventScoped(eventId, currentUserId, true);
        EventStatus currentStatus = event.getStatus();

        if (currentStatus == newStatus) {
            return event;
        }

        // Order strictly DRAFT -> REGISTRATION_OPEN -> JUDGING -> COMPLETED
        boolean validTransition = switch (currentStatus) {
            case DRAFT -> newStatus == EventStatus.REGISTRATION_OPEN;
            case REGISTRATION_OPEN -> newStatus == EventStatus.JUDGING;
            case JUDGING -> newStatus == EventStatus.COMPLETED;
            case COMPLETED -> false;
        };

        if (!validTransition) {
            throw new BusinessRuleViolationException(
                    String.format("Illegal status transition from %s to %s. Status must transition strictly in order DRAFT -> REGISTRATION_OPEN -> JUDGING -> COMPLETED",
                            currentStatus, newStatus)
            );
        }

        event.setStatus(newStatus);
        return eventRepository.save(event);
    }

    @Transactional(readOnly = true)
    public Event getEventById(Long eventId) {
        return eventRepository.findById(eventId)
                .orElseThrow(() -> new ResourceNotFoundException("Event not found with id: " + eventId));
    }

    @Transactional(readOnly = true)
    public List<Event> getAllEvents() {
        return eventRepository.findAllByOrderByCreatedAtDesc();
    }

    @Transactional(readOnly = true)
    public List<EventMember> getUserMemberships(Long currentUserId) {
        return eventMemberRepository.findByUserId(currentUserId);
    }

    @Transactional(readOnly = true)
    public Optional<EventMember> getEventMember(Long eventId, Long userId) {
        return eventMemberRepository.findByEventIdAndUserId(eventId, userId);
    }

    @Transactional(readOnly = true)
    public List<EventMember> getEventMembers(Long eventId) {
        return eventMemberRepository.findByEventId(eventId);
    }

    @Transactional
    public EventMember addMember(Long eventId, String email, EventRole role, Long currentUserId) {
        Event event = getEventScoped(eventId, currentUserId, true);

        if (event.getStatus() == EventStatus.COMPLETED) {
            throw new BusinessRuleViolationException("Cannot add members to a completed event");
        }

        if (role == EventRole.ORGANIZER) {
            throw new BusinessRuleViolationException("Cannot assign additional organizers");
        }

        User targetUser = userRepository.findByEmail(email.toLowerCase().trim())
                .orElseThrow(() -> new ResourceNotFoundException("No registered user found with email: " + email));

        Optional<EventMember> existing = eventMemberRepository.findByEventIdAndUserId(eventId, targetUser.getId());
        if (existing.isPresent()) {
            EventRole existingRole = existing.get().getRole();
            throw new BusinessRuleViolationException(
                    "User is already registered in this event as " + existingRole + ". A user can have only one role per event."
            );
        }

        EventMember member = new EventMember(event, targetUser, role);
        return eventMemberRepository.save(member);
    }

    @Transactional
    public void removeMember(Long eventId, Long memberId, Long currentUserId) {
        getEventScoped(eventId, currentUserId, true);

        EventMember member = eventMemberRepository.findById(memberId)
                .orElseThrow(() -> new ResourceNotFoundException("Event member not found: " + memberId));

        if (!member.getEvent().getId().equals(eventId)) {
            throw new UnauthorizedException("Member does not belong to this event");
        }

        if (member.getRole() == EventRole.ORGANIZER) {
            throw new BusinessRuleViolationException("Cannot remove the event organizer");
        }

        eventMemberRepository.delete(member);
    }

    public Event getEventScoped(Long eventId, Long currentUserId, boolean requireOrganizer) {
        Event event = getEventById(eventId);
        if (requireOrganizer) {
            EventMember member = eventMemberRepository.findByEventIdAndUserId(eventId, currentUserId)
                    .orElseThrow(() -> new UnauthorizedException("You are not authorized to manage this event"));
            if (member.getRole() != EventRole.ORGANIZER) {
                throw new UnauthorizedException("Only the event organizer can perform this operation");
            }
        }
        return event;
    }
}
