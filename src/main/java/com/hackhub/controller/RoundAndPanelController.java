package com.hackhub.controller;

import com.hackhub.config.CustomUserDetails;
import com.hackhub.exception.BusinessRuleViolationException;
import com.hackhub.exception.UnauthorizedException;
import com.hackhub.model.dto.CriterionCreateDto;
import com.hackhub.model.dto.RoundCreateDto;
import com.hackhub.service.PanelService;
import com.hackhub.service.RoundResultService;
import com.hackhub.service.RoundService;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

@Controller
@RequestMapping("/events/{id}/rounds")
public class RoundAndPanelController {

    private final RoundService roundService;
    private final PanelService panelService;
    private final RoundResultService roundResultService;

    public RoundAndPanelController(RoundService roundService,
                                   PanelService panelService,
                                   RoundResultService roundResultService) {
        this.roundService = roundService;
        this.panelService = panelService;
        this.roundResultService = roundResultService;
    }

    @PostMapping
    public String createRound(@PathVariable("id") Long id,
                              @RequestParam("name") String name,
                              @RequestParam(value = "advancePerPanel", defaultValue = "2") Integer advancePerPanel,
                              @AuthenticationPrincipal CustomUserDetails userDetails,
                              RedirectAttributes redirectAttributes) {
        try {
            roundService.createRound(id, new RoundCreateDto(name, advancePerPanel), userDetails.getId());
            redirectAttributes.addFlashAttribute("successMessage", "Round created successfully.");
        } catch (BusinessRuleViolationException | UnauthorizedException ex) {
            redirectAttributes.addFlashAttribute("errorMessage", ex.getMessage());
        }
        return "redirect:/events/" + id + "/manage?tab=rounds";
    }

    @PostMapping("/{roundId}/activate")
    public String activateRound(@PathVariable("id") Long id,
                                @PathVariable("roundId") Long roundId,
                                @AuthenticationPrincipal CustomUserDetails userDetails,
                                RedirectAttributes redirectAttributes) {
        try {
            roundService.activateRound(id, roundId, userDetails.getId());
            redirectAttributes.addFlashAttribute("successMessage", "Round activated successfully!");
        } catch (BusinessRuleViolationException | UnauthorizedException ex) {
            redirectAttributes.addFlashAttribute("errorMessage", ex.getMessage());
        }
        return "redirect:/events/" + id + "/manage?tab=rounds";
    }

    @PostMapping("/{roundId}/close")
    public String closeRound(@PathVariable("id") Long id,
                             @PathVariable("roundId") Long roundId,
                             @AuthenticationPrincipal CustomUserDetails userDetails,
                             RedirectAttributes redirectAttributes) {
        try {
            roundResultService.closeRound(id, roundId, userDetails.getId());
            redirectAttributes.addFlashAttribute("successMessage", "Round closed and results computed successfully!");
            return "redirect:/events/" + id + "/manage?tab=results";
        } catch (BusinessRuleViolationException | UnauthorizedException ex) {
            redirectAttributes.addFlashAttribute("errorMessage", ex.getMessage());
            return "redirect:/events/" + id + "/manage?tab=rounds";
        }
    }

    @PostMapping("/{roundId}/criteria")
    public String addCriterion(@PathVariable("id") Long id,
                               @PathVariable("roundId") Long roundId,
                               @RequestParam("name") String name,
                               @RequestParam("maxScore") Integer maxScore,
                               @RequestParam("weight") Integer weight,
                               @AuthenticationPrincipal CustomUserDetails userDetails,
                               RedirectAttributes redirectAttributes) {
        try {
            roundService.addCriterion(id, roundId, new CriterionCreateDto(name, maxScore, weight), userDetails.getId());
            redirectAttributes.addFlashAttribute("successMessage", "Criterion added successfully.");
        } catch (BusinessRuleViolationException | UnauthorizedException ex) {
            redirectAttributes.addFlashAttribute("errorMessage", ex.getMessage());
        }
        return "redirect:/events/" + id + "/manage?tab=rounds";
    }

    @PostMapping("/{roundId}/panels")
    public String createPanel(@PathVariable("id") Long id,
                              @PathVariable("roundId") Long roundId,
                              @RequestParam("name") String name,
                              @AuthenticationPrincipal CustomUserDetails userDetails,
                              RedirectAttributes redirectAttributes) {
        try {
            panelService.createPanel(id, roundId, name, userDetails.getId());
            redirectAttributes.addFlashAttribute("successMessage", "Panel created successfully.");
        } catch (BusinessRuleViolationException | UnauthorizedException ex) {
            redirectAttributes.addFlashAttribute("errorMessage", ex.getMessage());
        }
        return "redirect:/events/" + id + "/manage?tab=panels";
    }

    @PostMapping("/{roundId}/panels/{panelId}/judges")
    public String assignJudge(@PathVariable("id") Long id,
                              @PathVariable("roundId") Long roundId,
                              @PathVariable("panelId") Long panelId,
                              @RequestParam("judgeMemberId") Long judgeMemberId,
                              @AuthenticationPrincipal CustomUserDetails userDetails,
                              RedirectAttributes redirectAttributes) {
        try {
            panelService.assignJudgeToPanel(id, roundId, panelId, judgeMemberId, userDetails.getId());
            redirectAttributes.addFlashAttribute("successMessage", "Judge assigned to panel.");
        } catch (BusinessRuleViolationException | UnauthorizedException ex) {
            redirectAttributes.addFlashAttribute("errorMessage", ex.getMessage());
        }
        return "redirect:/events/" + id + "/manage?tab=panels";
    }

    @PostMapping("/{roundId}/panels/{panelId}/judges/{judgeMemberId}/remove")
    public String removeJudge(@PathVariable("id") Long id,
                              @PathVariable("roundId") Long roundId,
                              @PathVariable("panelId") Long panelId,
                              @PathVariable("judgeMemberId") Long judgeMemberId,
                              @AuthenticationPrincipal CustomUserDetails userDetails,
                              RedirectAttributes redirectAttributes) {
        try {
            panelService.removeJudgeFromPanel(id, roundId, panelId, judgeMemberId, userDetails.getId());
            redirectAttributes.addFlashAttribute("successMessage", "Judge removed from panel.");
        } catch (BusinessRuleViolationException | UnauthorizedException ex) {
            redirectAttributes.addFlashAttribute("errorMessage", ex.getMessage());
        }
        return "redirect:/events/" + id + "/manage?tab=panels";
    }

    @PostMapping("/{roundId}/panels/{panelId}/teams")
    public String assignTeam(@PathVariable("id") Long id,
                             @PathVariable("roundId") Long roundId,
                             @PathVariable("panelId") Long panelId,
                             @RequestParam("teamId") Long teamId,
                             @AuthenticationPrincipal CustomUserDetails userDetails,
                             RedirectAttributes redirectAttributes) {
        try {
            panelService.assignTeamToPanel(id, roundId, panelId, teamId, userDetails.getId());
            redirectAttributes.addFlashAttribute("successMessage", "Team assigned to panel.");
        } catch (BusinessRuleViolationException | UnauthorizedException ex) {
            redirectAttributes.addFlashAttribute("errorMessage", ex.getMessage());
        }
        return "redirect:/events/" + id + "/manage?tab=panels";
    }

    @PostMapping("/{roundId}/panels/{panelId}/teams/{teamId}/remove")
    public String removeTeam(@PathVariable("id") Long id,
                             @PathVariable("roundId") Long roundId,
                             @PathVariable("panelId") Long panelId,
                             @PathVariable("teamId") Long teamId,
                             @AuthenticationPrincipal CustomUserDetails userDetails,
                             RedirectAttributes redirectAttributes) {
        try {
            panelService.removeTeamFromPanel(id, roundId, panelId, teamId, userDetails.getId());
            redirectAttributes.addFlashAttribute("successMessage", "Team removed from panel.");
        } catch (BusinessRuleViolationException | UnauthorizedException ex) {
            redirectAttributes.addFlashAttribute("errorMessage", ex.getMessage());
        }
        return "redirect:/events/" + id + "/manage?tab=panels";
    }

    @PostMapping("/{roundId}/auto-balance")
    public String autoBalance(@PathVariable("id") Long id,
                              @PathVariable("roundId") Long roundId,
                              @AuthenticationPrincipal CustomUserDetails userDetails,
                              RedirectAttributes redirectAttributes) {
        try {
            panelService.autoBalanceTeams(id, roundId, userDetails.getId());
            redirectAttributes.addFlashAttribute("successMessage", "Teams auto-balanced across panels successfully.");
        } catch (BusinessRuleViolationException | UnauthorizedException ex) {
            redirectAttributes.addFlashAttribute("errorMessage", ex.getMessage());
        }
        return "redirect:/events/" + id + "/manage?tab=panels";
    }

    @PostMapping("/{roundId}/advance")
    public String advanceTopN(@PathVariable("id") Long id,
                              @PathVariable("roundId") Long roundId,
                              @RequestParam("advanceCount") int advanceCount,
                              @AuthenticationPrincipal CustomUserDetails userDetails,
                              RedirectAttributes redirectAttributes) {
        try {
            roundResultService.advanceTopN(id, roundId, advanceCount, userDetails.getId());
            redirectAttributes.addFlashAttribute("successMessage", "Advanced top " + advanceCount + " teams per panel.");
        } catch (BusinessRuleViolationException | UnauthorizedException ex) {
            redirectAttributes.addFlashAttribute("errorMessage", ex.getMessage());
        }
        return "redirect:/events/" + id + "/manage?tab=results";
    }

    @PostMapping("/{roundId}/results/{resultId}/toggle")
    public String toggleQualification(@PathVariable("id") Long id,
                                      @PathVariable("roundId") Long roundId,
                                      @PathVariable("resultId") Long resultId,
                                      @AuthenticationPrincipal CustomUserDetails userDetails,
                                      RedirectAttributes redirectAttributes) {
        try {
            roundResultService.toggleQualification(id, roundId, resultId, userDetails.getId());
            redirectAttributes.addFlashAttribute("successMessage", "Team qualification status updated.");
        } catch (BusinessRuleViolationException | UnauthorizedException ex) {
            redirectAttributes.addFlashAttribute("errorMessage", ex.getMessage());
        }
        return "redirect:/events/" + id + "/manage?tab=results";
    }
}
