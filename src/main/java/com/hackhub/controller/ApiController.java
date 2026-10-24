package com.hackhub.controller;

import com.hackhub.config.CustomUserDetails;
import com.hackhub.exception.BusinessRuleViolationException;
import com.hackhub.exception.UnauthorizedException;
import com.hackhub.model.dto.LeaderboardDto;
import com.hackhub.model.dto.ScoreResponseDto;
import com.hackhub.model.dto.ScoreSubmitDto;
import com.hackhub.service.LeaderboardService;
import com.hackhub.service.ScoringService;
import com.hackhub.service.TeamService;
import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

@RestController
@RequestMapping("/api/events/{id}")
public class ApiController {

    private final ScoringService scoringService;
    private final LeaderboardService leaderboardService;
    private final TeamService teamService;

    public ApiController(ScoringService scoringService,
                         LeaderboardService leaderboardService,
                         TeamService teamService) {
        this.scoringService = scoringService;
        this.leaderboardService = leaderboardService;
        this.teamService = teamService;
    }

    @PostMapping("/scores")
    public ResponseEntity<ScoreResponseDto> submitScore(@PathVariable("id") Long id,
                                                        @Valid @RequestBody ScoreSubmitDto dto,
                                                        @AuthenticationPrincipal CustomUserDetails userDetails) {
        if (userDetails == null) {
            return ResponseEntity.status(401).body(new ScoreResponseDto(false, null, null, null, null, null, null, "Authentication required"));
        }
        try {
            ScoreResponseDto response = scoringService.saveScore(id, dto, userDetails.getId());
            return ResponseEntity.ok(response);
        } catch (BusinessRuleViolationException | UnauthorizedException ex) {
            return ResponseEntity.badRequest().body(new ScoreResponseDto(false, null, dto.getTeamId(), dto.getCriterionId(), dto.getValue(), dto.getComment(), null, ex.getMessage()));
        }
    }

    @GetMapping("/leaderboard")
    public ResponseEntity<?> pollLeaderboard(@PathVariable("id") Long id,
                                             @AuthenticationPrincipal CustomUserDetails userDetails) {
        Long currentUserId = userDetails != null ? userDetails.getId() : null;
        try {
            LeaderboardDto dto = leaderboardService.getLeaderboard(id, currentUserId);
            return ResponseEntity.ok(dto);
        } catch (UnauthorizedException ex) {
            return ResponseEntity.status(403).body(Map.of("error", ex.getMessage()));
        } catch (BusinessRuleViolationException ex) {
            return ResponseEntity.badRequest().body(Map.of("error", ex.getMessage()));
        }
    }

    @PostMapping("/teams/{teamId}/check-in")
    public ResponseEntity<?> toggleCheckIn(@PathVariable("id") Long id,
                                           @PathVariable("teamId") Long teamId,
                                           @AuthenticationPrincipal CustomUserDetails userDetails) {
        if (userDetails == null) {
            return ResponseEntity.status(401).body(Map.of("success", false, "message", "Authentication required"));
        }
        try {
            boolean checkedIn = teamService.toggleCheckIn(id, teamId, userDetails.getId());
            return ResponseEntity.ok(Map.of("success", true, "checkedIn", checkedIn));
        } catch (BusinessRuleViolationException | UnauthorizedException ex) {
            return ResponseEntity.badRequest().body(Map.of("success", false, "message", ex.getMessage()));
        }
    }
}
