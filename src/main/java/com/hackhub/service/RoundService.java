package com.hackhub.service;

import com.hackhub.exception.BusinessRuleViolationException;
import com.hackhub.exception.ResourceNotFoundException;
import com.hackhub.exception.UnauthorizedException;
import com.hackhub.model.dto.CriterionCreateDto;
import com.hackhub.model.dto.RoundCreateDto;
import com.hackhub.model.entity.*;
import com.hackhub.model.enums.EventRole;
import com.hackhub.model.enums.EventStatus;
import com.hackhub.model.enums.RoundStatus;
import com.hackhub.repository.*;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
public class RoundService {

    private final RoundRepository roundRepository;
    private final CriterionRepository criterionRepository;
    private final PanelRepository panelRepository;
    private final EventRepository eventRepository;
    private final EventMemberRepository eventMemberRepository;
    private final ScoreRepository scoreRepository;

    public RoundService(RoundRepository roundRepository,
                        CriterionRepository criterionRepository,
                        PanelRepository panelRepository,
                        EventRepository eventRepository,
                        EventMemberRepository eventMemberRepository,
                        ScoreRepository scoreRepository) {
        this.roundRepository = roundRepository;
        this.criterionRepository = criterionRepository;
        this.panelRepository = panelRepository;
        this.eventRepository = eventRepository;
        this.eventMemberRepository = eventMemberRepository;
        this.scoreRepository = scoreRepository;
    }

    private void verifyOrganizer(Long eventId, Long currentUserId) {
        EventMember member = eventMemberRepository.findByEventIdAndUserId(eventId, currentUserId)
                .orElseThrow(() -> new UnauthorizedException("You are not authorized for this event"));
        if (member.getRole() != EventRole.ORGANIZER) {
            throw new UnauthorizedException("Only the event organizer can perform this operation");
        }
    }

    @Transactional
    public Round createRound(Long eventId, RoundCreateDto dto, Long currentUserId) {
        verifyOrganizer(eventId, currentUserId);

        Event event = eventRepository.findById(eventId)
                .orElseThrow(() -> new ResourceNotFoundException("Event not found with id: " + eventId));

        if (event.getStatus() == EventStatus.COMPLETED) {
            throw new BusinessRuleViolationException("Cannot add rounds to a completed event");
        }

        int currentRoundCount = roundRepository.countByEventId(eventId);
        if (currentRoundCount >= 5) {
            throw new BusinessRuleViolationException("An event cannot have more than 5 rounds (defined limit: 1-5 rounds)");
        }

        int nextRoundNumber = currentRoundCount + 1;
        Round round = new Round(event, nextRoundNumber, dto.getName().trim(), dto.getAdvancePerPanel());
        return roundRepository.save(round);
    }

    @Transactional
    public Criterion addCriterion(Long eventId, Long roundId, CriterionCreateDto dto, Long currentUserId) {
        verifyOrganizer(eventId, currentUserId);

        Round round = roundRepository.findById(roundId)
                .orElseThrow(() -> new ResourceNotFoundException("Round not found with id: " + roundId));

        if (!round.getEvent().getId().equals(eventId)) {
            throw new UnauthorizedException("Round does not belong to this event");
        }

        if (round.getStatus() == RoundStatus.CLOSED) {
            throw new BusinessRuleViolationException("Cannot add criteria to a closed round");
        }

        // Criteria lock permanently once the first score in that round is saved
        if (scoreRepository.existsByRoundId(roundId)) {
            throw new BusinessRuleViolationException("Criteria lock permanently once the first score in that round is saved");
        }

        // Validate weight
        List<Criterion> existingCriteria = criterionRepository.findByRoundId(roundId);
        int currentTotalWeight = existingCriteria.stream().mapToInt(Criterion::getWeight).sum();
        if (currentTotalWeight + dto.getWeight() > 100) {
            throw new BusinessRuleViolationException(
                    "Total criteria weight cannot exceed 100%. Current total: " + currentTotalWeight + "%, added: " + dto.getWeight() + "%"
            );
        }

        Criterion criterion = new Criterion(round, dto.getName().trim(), dto.getMaxScore(), dto.getWeight());
        return criterionRepository.save(criterion);
    }

    @Transactional
    public Round activateRound(Long eventId, Long roundId, Long currentUserId) {
        verifyOrganizer(eventId, currentUserId);

        Round round = roundRepository.findById(roundId)
                .orElseThrow(() -> new ResourceNotFoundException("Round not found with id: " + roundId));

        if (!round.getEvent().getId().equals(eventId)) {
            throw new UnauthorizedException("Round does not belong to this event");
        }

        Event event = round.getEvent();
        if (event.getStatus() != EventStatus.JUDGING) {
            throw new BusinessRuleViolationException("A round can only be activated when the event is in JUDGING status (current status: " + event.getStatus() + ")");
        }

        if (round.getStatus() == RoundStatus.ACTIVE) {
            return round;
        }

        if (round.getStatus() == RoundStatus.CLOSED) {
            throw new BusinessRuleViolationException("Cannot reactivate a closed round");
        }

        // Check if another round is active
        roundRepository.findByEventIdAndStatus(eventId, RoundStatus.ACTIVE).ifPresent(activeRound -> {
            if (!activeRound.getId().equals(roundId)) {
                throw new BusinessRuleViolationException("Another round (Round " + activeRound.getNumber() + ") is currently ACTIVE. Please close it first.");
            }
        });

        // If round number > 1, verify previous round is CLOSED
        if (round.getNumber() > 1) {
            Round prevRound = roundRepository.findByEventIdAndNumber(eventId, round.getNumber() - 1)
                    .orElseThrow(() -> new BusinessRuleViolationException("Previous round not found"));
            if (prevRound.getStatus() != RoundStatus.CLOSED) {
                throw new BusinessRuleViolationException("Round " + prevRound.getNumber() + " must be CLOSED before Round " + round.getNumber() + " can be activated");
            }
        }

        // Weights must sum to exactly 100
        List<Criterion> criteria = criterionRepository.findByRoundId(roundId);
        int totalWeight = criteria.stream().mapToInt(Criterion::getWeight).sum();
        if (totalWeight != 100) {
            throw new BusinessRuleViolationException("Criteria weights per round must sum to exactly 100% before activation (current sum: " + totalWeight + "%)");
        }

        // Must have at least one panel
        List<Panel> panels = panelRepository.findByRoundId(roundId);
        if (panels.isEmpty()) {
            throw new BusinessRuleViolationException("Round must have at least one panel before activation");
        }

        // Enforce: The FINAL round must have exactly one panel
        List<Round> allRounds = roundRepository.findByEventIdOrderByNumberAsc(eventId);
        int maxRoundNumber = allRounds.stream().mapToInt(Round::getNumber).max().orElse(1);
        if (round.getNumber() == maxRoundNumber) {
            if (panels.size() != 1) {
                throw new BusinessRuleViolationException("The FINAL round must have exactly one panel (current panels: " + panels.size() + ")");
            }
        }

        round.setStatus(RoundStatus.ACTIVE);
        return roundRepository.save(round);
    }

    @Transactional(readOnly = true)
    public Round getRoundById(Long roundId) {
        return roundRepository.findById(roundId)
                .orElseThrow(() -> new ResourceNotFoundException("Round not found with id: " + roundId));
    }

    @Transactional(readOnly = true)
    public List<Round> getRoundsForEvent(Long eventId) {
        return roundRepository.findByEventIdOrderByNumberAsc(eventId);
    }

    @Transactional(readOnly = true)
    public List<Criterion> getCriteriaForRound(Long roundId) {
        return criterionRepository.findByRoundId(roundId);
    }
}
