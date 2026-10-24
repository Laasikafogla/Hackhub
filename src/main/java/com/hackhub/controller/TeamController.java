package com.hackhub.controller;

import com.hackhub.config.CustomUserDetails;
import com.hackhub.exception.BusinessRuleViolationException;
import com.hackhub.exception.UnauthorizedException;
import com.hackhub.model.dto.TeamCreateDto;
import com.hackhub.model.dto.TeamUpdateDto;
import com.hackhub.model.entity.Event;
import com.hackhub.model.entity.Team;
import com.hackhub.model.entity.TeamMember;
import com.hackhub.service.EventService;
import com.hackhub.service.TeamService;
import jakarta.validation.Valid;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.validation.BindingResult;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import java.util.stream.Collectors;

@Controller
@RequestMapping("/events/{id}/teams")
public class TeamController {

    private final TeamService teamService;
    private final EventService eventService;

    public TeamController(TeamService teamService, EventService eventService) {
        this.teamService = teamService;
        this.eventService = eventService;
    }

    @GetMapping("/new")
    public String showRegisterForm(@PathVariable("id") Long id,
                                   Model model,
                                   @AuthenticationPrincipal CustomUserDetails userDetails) {
        Event event = eventService.getEventById(id);
        if (!model.containsAttribute("teamDto")) {
            model.addAttribute("teamDto", new TeamCreateDto());
        }
        model.addAttribute("event", event);
        model.addAttribute("pageTitle", "Register Team — " + event.getTitle());
        return "teams/register";
    }

    @PostMapping
    public String createTeam(@PathVariable("id") Long id,
                             @Valid @ModelAttribute("teamDto") TeamCreateDto teamDto,
                             BindingResult bindingResult,
                             @AuthenticationPrincipal CustomUserDetails userDetails,
                             Model model,
                             RedirectAttributes redirectAttributes) {
        Event event = eventService.getEventById(id);
        if (bindingResult.hasErrors()) {
            model.addAttribute("event", event);
            model.addAttribute("pageTitle", "Register Team — " + event.getTitle());
            return "teams/register";
        }

        try {
            Team team = teamService.registerTeam(id, teamDto, userDetails.getId());
            redirectAttributes.addFlashAttribute("successMessage", "Team '" + team.getName() + "' registered successfully!");
            return "redirect:/events/" + id + "/teams/" + team.getId();
        } catch (BusinessRuleViolationException | UnauthorizedException ex) {
            model.addAttribute("event", event);
            model.addAttribute("errorMessage", ex.getMessage());
            model.addAttribute("pageTitle", "Register Team — " + event.getTitle());
            return "teams/register";
        }
    }

    @GetMapping("/{teamId}")
    public String teamDetail(@PathVariable("id") Long id,
                             @PathVariable("teamId") Long teamId,
                             @AuthenticationPrincipal CustomUserDetails userDetails,
                             Model model) {
        Event event = eventService.getEventById(id);
        Team team = teamService.getTeamById(teamId);

        boolean canEdit = false;
        if (userDetails != null) {
            boolean isCreator = team.getCreatedBy().getId().equals(userDetails.getId());
            boolean isOrganizer = eventService.getEventMember(id, userDetails.getId())
                    .map(m -> m.getRole() == com.hackhub.model.enums.EventRole.ORGANIZER)
                    .orElse(false);
            canEdit = (isCreator || isOrganizer) && (event.getStatus() != com.hackhub.model.enums.EventStatus.JUDGING && event.getStatus() != com.hackhub.model.enums.EventStatus.COMPLETED);
        }

        model.addAttribute("event", event);
        model.addAttribute("team", team);
        model.addAttribute("canEdit", canEdit);
        model.addAttribute("pageTitle", team.getName() + " — Team Details");
        return "teams/detail";
    }

    @GetMapping("/{teamId}/edit")
    public String showEditForm(@PathVariable("id") Long id,
                               @PathVariable("teamId") Long teamId,
                               @AuthenticationPrincipal CustomUserDetails userDetails,
                               Model model) {
        Event event = eventService.getEventById(id);
        Team team = teamService.getTeamById(teamId);

        if (!model.containsAttribute("teamDto")) {
            String memberNames = team.getMembers().stream().map(TeamMember::getName).collect(Collectors.joining(", "));
            TeamUpdateDto dto = new TeamUpdateDto(team.getName(), team.getProjectTitle(), team.getDescription(), team.getRepoUrl(), memberNames);
            model.addAttribute("teamDto", dto);
        }

        model.addAttribute("event", event);
        model.addAttribute("team", team);
        model.addAttribute("pageTitle", "Edit " + team.getName());
        return "teams/edit";
    }

    @PostMapping("/{teamId}/edit")
    public String updateTeam(@PathVariable("id") Long id,
                             @PathVariable("teamId") Long teamId,
                             @Valid @ModelAttribute("teamDto") TeamUpdateDto teamDto,
                             BindingResult bindingResult,
                             @AuthenticationPrincipal CustomUserDetails userDetails,
                             Model model,
                             RedirectAttributes redirectAttributes) {
        Event event = eventService.getEventById(id);
        Team team = teamService.getTeamById(teamId);

        if (bindingResult.hasErrors()) {
            model.addAttribute("event", event);
            model.addAttribute("team", team);
            model.addAttribute("pageTitle", "Edit " + team.getName());
            return "teams/edit";
        }

        try {
            teamService.updateTeam(id, teamId, teamDto, userDetails.getId());
            redirectAttributes.addFlashAttribute("successMessage", "Team updated successfully!");
            return "redirect:/events/" + id + "/teams/" + teamId;
        } catch (BusinessRuleViolationException | UnauthorizedException ex) {
            model.addAttribute("event", event);
            model.addAttribute("team", team);
            model.addAttribute("errorMessage", ex.getMessage());
            model.addAttribute("pageTitle", "Edit " + team.getName());
            return "teams/edit";
        }
    }

    @PostMapping("/{teamId}/disqualify")
    public String disqualifyTeam(@PathVariable("id") Long id,
                                 @PathVariable("teamId") Long teamId,
                                 @RequestParam("reason") String reason,
                                 @AuthenticationPrincipal CustomUserDetails userDetails,
                                 RedirectAttributes redirectAttributes) {
        try {
            teamService.disqualifyTeam(id, teamId, reason, userDetails.getId());
            redirectAttributes.addFlashAttribute("successMessage", "Team disqualified.");
        } catch (BusinessRuleViolationException | UnauthorizedException ex) {
            redirectAttributes.addFlashAttribute("errorMessage", ex.getMessage());
        }
        return "redirect:/events/" + id + "/manage?tab=teams";
    }

    @PostMapping("/{teamId}/reinstate")
    public String reinstateTeam(@PathVariable("id") Long id,
                                @PathVariable("teamId") Long teamId,
                                @AuthenticationPrincipal CustomUserDetails userDetails,
                                RedirectAttributes redirectAttributes) {
        try {
            teamService.reinstateTeam(id, teamId, userDetails.getId());
            redirectAttributes.addFlashAttribute("successMessage", "Team reinstated.");
        } catch (BusinessRuleViolationException | UnauthorizedException ex) {
            redirectAttributes.addFlashAttribute("errorMessage", ex.getMessage());
        }
        return "redirect:/events/" + id + "/manage?tab=teams";
    }

    @PostMapping("/{teamId}/check-in")
    public String toggleCheckIn(@PathVariable("id") Long id,
                                @PathVariable("teamId") Long teamId,
                                @AuthenticationPrincipal CustomUserDetails userDetails,
                                RedirectAttributes redirectAttributes) {
        try {
            boolean checkedIn = teamService.toggleCheckIn(id, teamId, userDetails.getId());
            redirectAttributes.addFlashAttribute("successMessage", "Team check-in toggled: " + (checkedIn ? "Checked In" : "Pending"));
        } catch (BusinessRuleViolationException | UnauthorizedException ex) {
            redirectAttributes.addFlashAttribute("errorMessage", ex.getMessage());
        }
        return "redirect:/events/" + id + "/volunteer";
    }
}
