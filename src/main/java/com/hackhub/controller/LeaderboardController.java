package com.hackhub.controller;

import com.hackhub.config.CustomUserDetails;
import com.hackhub.model.dto.LeaderboardDto;
import com.hackhub.service.LeaderboardService;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;

@Controller
@RequestMapping("/events/{id}/leaderboard")
public class LeaderboardController {

    private final LeaderboardService leaderboardService;

    public LeaderboardController(LeaderboardService leaderboardService) {
        this.leaderboardService = leaderboardService;
    }

    @GetMapping
    public String showLeaderboard(@PathVariable("id") Long id,
                                  @AuthenticationPrincipal CustomUserDetails userDetails,
                                  Model model) {
        Long currentUserId = userDetails != null ? userDetails.getId() : null;
        LeaderboardDto leaderboard = leaderboardService.getLeaderboard(id, currentUserId);

        model.addAttribute("leaderboard", leaderboard);
        model.addAttribute("pageTitle", "Leaderboard — " + leaderboard.getEventTitle());

        return "events/leaderboard";
    }
}
