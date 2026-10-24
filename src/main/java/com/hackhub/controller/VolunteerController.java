package com.hackhub.controller;

import com.hackhub.config.CustomUserDetails;
import com.hackhub.exception.UnauthorizedException;
import com.hackhub.model.entity.*;
import com.hackhub.model.enums.EventRole;
import com.hackhub.repository.*;
import com.hackhub.service.EventService;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;

import java.util.List;

@Controller
@RequestMapping("/events/{id}/volunteer")
public class VolunteerController {

    private final EventService eventService;
    private final EventMemberRepository eventMemberRepository;
    private final RoundRepository roundRepository;
    private final PanelRepository panelRepository;
    private final PanelTeamRepository panelTeamRepository;

    public VolunteerController(EventService eventService,
                               EventMemberRepository eventMemberRepository,
                               RoundRepository roundRepository,
                               PanelRepository panelRepository,
                               PanelTeamRepository panelTeamRepository) {
        this.eventService = eventService;
        this.eventMemberRepository = eventMemberRepository;
        this.roundRepository = roundRepository;
        this.panelRepository = panelRepository;
        this.panelTeamRepository = panelTeamRepository;
    }

    @GetMapping
    public String volunteerSchedule(@PathVariable("id") Long id,
                                    @AuthenticationPrincipal CustomUserDetails userDetails,
                                    Model model) {
        Event event = eventService.getEventById(id);

        EventMember member = eventMemberRepository.findByEventIdAndUserId(id, userDetails.getId())
                .orElseThrow(() -> new UnauthorizedException("You are not registered in this event"));

        if (member.getRole() != EventRole.VOLUNTEER && member.getRole() != EventRole.ORGANIZER) {
            throw new UnauthorizedException("Only volunteers and organizers can view the volunteer schedule");
        }

        List<Round> rounds = roundRepository.findByEventIdOrderByNumberAsc(id);
        List<Panel> panels = panelRepository.findAll().stream()
                .filter(p -> p.getRound().getEvent().getId().equals(id))
                .toList();

        model.addAttribute("event", event);
        model.addAttribute("rounds", rounds);
        model.addAttribute("panels", panels);
        model.addAttribute("pageTitle", "Volunteer Schedule — " + event.getTitle());

        return "volunteer/schedule";
    }
}
