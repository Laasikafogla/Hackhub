package com.hackhub.controller;

import com.hackhub.config.CustomUserDetails;
import com.hackhub.exception.BusinessRuleViolationException;
import com.hackhub.exception.UnauthorizedException;
import com.hackhub.model.dto.EventCreateDto;
import com.hackhub.model.dto.MemberAddDto;
import com.hackhub.model.entity.*;
import com.hackhub.model.enums.EventRole;
import com.hackhub.model.enums.EventStatus;
import com.hackhub.service.*;
import jakarta.validation.Valid;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.validation.BindingResult;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import java.util.List;
import java.util.Optional;

@Controller
@RequestMapping("/events")
public class EventController {

    private final EventService eventService;
    private final TeamService teamService;
    private final RoundService roundService;
    private final PanelService panelService;
    private final RoundResultService roundResultService;

    public EventController(EventService eventService,
                           TeamService teamService,
                           RoundService roundService,
                           PanelService panelService,
                           RoundResultService roundResultService) {
        this.eventService = eventService;
        this.teamService = teamService;
        this.roundService = roundService;
        this.panelService = panelService;
        this.roundResultService = roundResultService;
    }

    @GetMapping("/new")
    public String showCreateForm(Model model) {
        if (!model.containsAttribute("eventDto")) {
            model.addAttribute("eventDto", new EventCreateDto());
        }
        model.addAttribute("pageTitle", "Create Hackathon");
        return "events/create";
    }

    @PostMapping
    public String createEvent(@Valid @ModelAttribute("eventDto") EventCreateDto eventDto,
                              BindingResult bindingResult,
                              @AuthenticationPrincipal CustomUserDetails userDetails,
                              Model model,
                              RedirectAttributes redirectAttributes) {
        if (bindingResult.hasErrors()) {
            model.addAttribute("pageTitle", "Create Hackathon");
            return "events/create";
        }

        Event event = eventService.createEvent(eventDto, userDetails.getId());
        redirectAttributes.addFlashAttribute("successMessage", "Event created successfully!");
        return "redirect:/events/" + event.getId() + "/manage";
    }

    @GetMapping("/{id}")
    public String eventDetail(@PathVariable("id") Long id,
                              @AuthenticationPrincipal CustomUserDetails userDetails,
                              Model model) {
        Event event = eventService.getEventById(id);
        List<Team> teams = teamService.getTeamsForEvent(id);
        List<Round> rounds = roundService.getRoundsForEvent(id);

        EventRole userRole = null;
        Team userTeam = null;
        if (userDetails != null) {
            Optional<EventMember> member = eventService.getEventMember(id, userDetails.getId());
            if (member.isPresent()) {
                userRole = member.get().getRole();
            }
            userTeam = teams.stream()
                    .filter(t -> t.getCreatedBy().getId().equals(userDetails.getId()))
                    .findFirst()
                    .orElse(null);
        }

        model.addAttribute("event", event);
        model.addAttribute("teams", teams);
        model.addAttribute("rounds", rounds);
        model.addAttribute("userRole", userRole);
        model.addAttribute("userTeam", userTeam);
        model.addAttribute("pageTitle", event.getTitle());
        return "events/detail";
    }

    @GetMapping("/{id}/edit")
    public String showEditForm(@PathVariable("id") Long id,
                               @AuthenticationPrincipal CustomUserDetails userDetails,
                               Model model) {
        Event event = eventService.getEventScoped(id, userDetails.getId(), true);
        if (!model.containsAttribute("eventDto")) {
            model.addAttribute("eventDto", new EventCreateDto(event.getTitle(), event.getDescription()));
        }
        model.addAttribute("event", event);
        model.addAttribute("pageTitle", "Edit " + event.getTitle());
        return "events/edit";
    }

    @PostMapping("/{id}/edit")
    public String updateEvent(@PathVariable("id") Long id,
                              @Valid @ModelAttribute("eventDto") EventCreateDto eventDto,
                              BindingResult bindingResult,
                              @AuthenticationPrincipal CustomUserDetails userDetails,
                              Model model,
                              RedirectAttributes redirectAttributes) {
        Event event = eventService.getEventScoped(id, userDetails.getId(), true);
        if (bindingResult.hasErrors()) {
            model.addAttribute("event", event);
            model.addAttribute("pageTitle", "Edit " + event.getTitle());
            return "events/edit";
        }

        try {
            eventService.updateEvent(id, eventDto, userDetails.getId());
            redirectAttributes.addFlashAttribute("successMessage", "Event details updated successfully.");
            return "redirect:/events/" + id + "/manage";
        } catch (BusinessRuleViolationException ex) {
            model.addAttribute("event", event);
            model.addAttribute("errorMessage", ex.getMessage());
            model.addAttribute("pageTitle", "Edit " + event.getTitle());
            return "events/edit";
        }
    }

    @PostMapping("/{id}/status")
    public String changeStatus(@PathVariable("id") Long id,
                               @RequestParam("status") EventStatus status,
                               @AuthenticationPrincipal CustomUserDetails userDetails,
                               RedirectAttributes redirectAttributes) {
        try {
            eventService.changeStatus(id, status, userDetails.getId());
            redirectAttributes.addFlashAttribute("successMessage", "Event status updated to " + status);
        } catch (BusinessRuleViolationException | UnauthorizedException ex) {
            redirectAttributes.addFlashAttribute("errorMessage", ex.getMessage());
        }
        return "redirect:/events/" + id + "/manage";
    }

    @GetMapping("/{id}/manage")
    public String manageEvent(@PathVariable("id") Long id,
                              @RequestParam(value = "tab", defaultValue = "overview") String tab,
                              @AuthenticationPrincipal CustomUserDetails userDetails,
                              Model model) {
        Event event = eventService.getEventScoped(id, userDetails.getId(), true);
        List<Team> teams = teamService.getTeamsForEvent(id);
        List<EventMember> members = eventService.getEventMembers(id);
        List<Round> rounds = roundService.getRoundsForEvent(id);

        model.addAttribute("event", event);
        model.addAttribute("teams", teams);
        model.addAttribute("members", members);
        model.addAttribute("rounds", rounds);
        model.addAttribute("activeTab", tab);
        model.addAttribute("pageTitle", "Manage " + event.getTitle());

        return "events/manage";
    }

    @PostMapping("/{id}/members")
    public String addMember(@PathVariable("id") Long id,
                            @RequestParam("email") String email,
                            @RequestParam("role") EventRole role,
                            @AuthenticationPrincipal CustomUserDetails userDetails,
                            RedirectAttributes redirectAttributes) {
        try {
            eventService.addMember(id, email, role, userDetails.getId());
            redirectAttributes.addFlashAttribute("successMessage", "Added " + email + " as " + role);
        } catch (BusinessRuleViolationException | UnauthorizedException ex) {
            redirectAttributes.addFlashAttribute("errorMessage", ex.getMessage());
        }
        return "redirect:/events/" + id + "/manage?tab=members";
    }

    @PostMapping("/{id}/members/{memberId}/remove")
    public String removeMember(@PathVariable("id") Long id,
                               @PathVariable("memberId") Long memberId,
                               @AuthenticationPrincipal CustomUserDetails userDetails,
                               RedirectAttributes redirectAttributes) {
        try {
            eventService.removeMember(id, memberId, userDetails.getId());
            redirectAttributes.addFlashAttribute("successMessage", "Member removed successfully.");
        } catch (BusinessRuleViolationException | UnauthorizedException ex) {
            redirectAttributes.addFlashAttribute("errorMessage", ex.getMessage());
        }
        return "redirect:/events/" + id + "/manage?tab=members";
    }
}
