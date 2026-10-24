# HackHub Viva Technical Notes

This document provides architectural diagrams, mathematical formulations, security analysis, and 20 in-depth Viva Q&As referencing the production codebase.

---

## 1. System Architecture Diagram

```mermaid
flowchart TD
    subgraph ClientLayer ["Client Layer (Browser)"]
        UI["Thymeleaf UI + hackhub.css"]
        JS["Vanilla JS (hackhub.js)"]
        Lucide["Lucide Icons CDN"]
        ChartJS["Chart.js CDN"]
    end

    subgraph SecurityLayer ["Security & Routing"]
        SecFilter["Spring Security FilterChain (SecurityConfig)"]
        AuthFilter["CustomUserDetails & PasswordEncoder (BCrypt)"]
    end

    subgraph ControllerLayer ["Controller Layer"]
        AuthController["AuthController"]
        EventController["EventController"]
        TeamController["TeamController"]
        RoundPanelController["RoundAndPanelController"]
        JudgeController["JudgeController"]
        VolunteerController["VolunteerController"]
        LeaderboardController["LeaderboardController"]
        ApiController["ApiController (REST /api/**)"]
    end

    subgraph ServiceLayer ["Service Layer (Business Logic & Authorization)"]
        UserService["UserService"]
        EventService["EventService"]
        TeamService["TeamService"]
        RoundService["RoundService"]
        PanelService["PanelService"]
        ScoringService["ScoringService"]
        RoundResultService["RoundResultService"]
        LeaderboardService["LeaderboardService"]
    end

    subgraph RepositoryLayer ["Data Access Layer (Spring Data JPA)"]
        UserRepo["UserRepository"]
        EventRepo["EventRepository"]
        MemberRepo["EventMemberRepository"]
        TeamRepo["TeamRepository"]
        RoundRepo["RoundRepository"]
        PanelRepo["PanelRepository"]
        ScoreRepo["ScoreRepository"]
        ResultRepo["RoundResultRepository"]
    end

    subgraph StorageLayer ["Persistence Layer"]
        H2Dev[("H2 File: ./data/hackhub (Dev/Demo)")]
        H2Mem[("H2 In-Memory (Test)")]
        Postgres[("PostgreSQL (Prod)")]
    end

    UI --> SecFilter
    JS --> SecFilter
    SecFilter --> AuthFilter
    AuthFilter --> ControllerLayer
    ControllerLayer --> ServiceLayer
    ServiceLayer --> RepositoryLayer
    RepositoryLayer --> StorageLayer
```

---

## 2. The Panel Fairness Rule & Its Limitations

### The Rule
In preliminary rounds where a hackathon has large numbers of teams (e.g., 50 teams), judging all teams sequentially with one judging panel causes evaluation fatigue and delays. HackHub partitions teams into parallel `Panel` entities within a `Round`.
- **Deterministic Auto-Balancing**: Implemented in `PanelService.autoBalanceTeams(Long eventId, Long roundId, Long currentUserId)`. Teams are sorted deterministically by their registration timestamp (`createdAt`) and primary key `id`, and distributed across $K$ panels via round-robin ($i \pmod K$).
- **Intra-Panel Fairness**: Every judge assigned to a panel evaluates every non-disqualified team in that panel across all criteria.
- **Single Final Panel**: In the final championship round, `RoundService.activateRound` strictly enforces that `panels.size() == 1` so that all finalists are evaluated by the exact same judges.

### Theoretical Limitation & Strict Ranking Impact
- **Inter-Panel Calibration Variance (Harsh vs. Lenient Judges)**: Because judges in Panel A do not evaluate teams in Panel B, a 85/100 from a strict panel may represent higher technical quality than a 92/100 from a lenient panel.
- **Mitigation Strategy in HackHub**: Teams are only ranked *relative to peers within their assigned panel* (`rankInPanel`), and advancement uses `advancePerPanel` (e.g., top 2 per panel advance), preventing inter-panel score skew from unfairly eliminating teams from stricter panels. In the final round, all teams compete in a single unified panel to determine the overall winners.

---

## 3. The Weighted-Score Formula

For a given `Round`, let $C$ be the set of evaluation criteria, where each criterion $c \in C$ has a maximum achievable score $\text{maxScore}_c$ and an integer weight $\text{weight}_c$. HackHub enforces:
$$\sum_{c \in C} \text{weight}_c = 100$$

### Individual Judge Evaluation
When judge $j$ evaluates team $t$ on criterion $c$, recording value $v_{j, t, c} \in [0, \text{maxScore}_c]$:
$$\text{ScoreContribution}(j, t, c) = \frac{v_{j, t, c}}{\text{maxScore}_c} \times \text{weight}_c$$

The total weighted score awarded by judge $j$ to team $t$ (calculated in `ScoringService.calculateJudgeTeamWeightedTotal`):
$$S(j, t) = \sum_{c \in C} \left( \frac{v_{j, t, c}}{\text{maxScore}_c} \times \text{weight}_c \right)$$

### Aggregated Panel Team Mean
When the round is closed in `RoundResultService.closeRound`, let $J_p$ be the set of judges assigned to panel $p$. The team's panel weighted average is computed as the arithmetic mean of all panel judges:
$$\text{weightedAvg}(t) = \frac{1}{|J_p|} \sum_{j \in J_p} S(j, t)$$

### Deterministic Tie-Breaking
When two teams in the same panel have identical `weightedAvg`:
1. The team with earlier registration timestamp `team.getCreatedAt()` wins.
2. If timestamps are identical, the lower `team.getId()` breaks the tie.

---

## 4. Authorization Strategy & Multi-Tenant Scoping

1. **Authentication Principal**: Uses Spring Security session authentication. The current user ID is obtained server-side from `CustomUserDetails` via `SecurityUtils.getCurrentUserId()`. Client-sent user, member, or role IDs are never trusted.
2. **Event-Scoped Permissions**:
   - Every modification checks ownership via `EventMemberRepository.findByEventIdAndUserId(eventId, userId)`.
   - Creating an event automatically registers the creator as an `EventMember` with role `ORGANIZER`.
   - Method `EventService.getEventScoped(eventId, userId, requireOrganizer)` ensures Organizer A cannot view or alter Organizer B's events.
3. **Role Exclusivity**:
   - Enforced in `EventService.addMember` and `TeamService.registerTeam`: A user cannot hold multiple roles in the same event (e.g., a JUDGE or VOLUNTEER cannot participate in a team).
4. **Data Isolation for Scoring**:
   - `ScoringService.saveScore` verifies the judge is assigned to the panel containing the target team. Judges cannot view or score teams assigned to other panels.
   - Public users and volunteers can never inspect raw judge scores; only final aggregated rankings are shown on the leaderboard after the event reaches `COMPLETED`.

---

## 5. Twenty (20) Viva Technical Questions & Answers

### Q1: How is user authentication implemented and where is password encryption handled?
**Answer**: Authentication is managed by Spring Security in `com.hackhub.config.SecurityConfig` using session cookies and BCrypt password hashing. When a user registers via `com.hackhub.service.UserService.register(RegisterDto dto)`, the raw password is encrypted using `org.springframework.security.crypto.password.PasswordEncoder.encode()` before persisting the `User` entity to `UserRepository`.

### Q2: How does HackHub enforce that a user can only be an organizer, judge, volunteer, or participant in an event, but never two simultaneously?
**Answer**: In `com.hackhub.model.entity.EventMember`, a database unique constraint `@UniqueConstraint(name = "uk_event_user", columnNames = {"event_id", "user_id"})` guarantees at most one role per user per event. Furthermore, in `EventService.addMember()` and `TeamService.registerTeam()`, the service layer explicitly checks existing event memberships and rejects any request where a judge or volunteer attempts to register a team or change roles.

### Q3: How are illegal event status transitions prevented?
**Answer**: In `EventService.changeStatus(Long eventId, EventStatus newStatus, Long currentUserId)`, an explicit state machine switch statement enforces the exact forward progression `DRAFT -> REGISTRATION_OPEN -> JUDGING -> COMPLETED`. Any invalid transition (such as skipping to `COMPLETED` from `DRAFT` or attempting to revert from `JUDGING` to `REGISTRATION_OPEN`) throws a `BusinessRuleViolationException`.

### Q4: How is event data isolation guaranteed between different organizers?
**Answer**: Every query is scoped by `eventId` and verified against the authenticated user's ID via `EventService.getEventScoped(Long eventId, Long currentUserId, boolean requireOrganizer)`. If the current user does not hold an `EventMember` record with role `ORGANIZER` for that specific event, an `UnauthorizedException` is thrown, preventing Organizer A from modifying Organizer B's event.

### Q5: When are teams allowed to register and edit their submissions?
**Answer**: In `TeamService.registerTeam()`, teams can only register when `event.getStatus() == EventStatus.REGISTRATION_OPEN`. In `TeamService.updateTeam()`, the team creator or organizer is permitted to update team details only while the event is in `DRAFT` or `REGISTRATION_OPEN`. Once the status transitions to `JUDGING` or `COMPLETED`, updates are locked and rejected with a `BusinessRuleViolationException`.

### Q6: How does the application ensure repository URLs are valid and safe?
**Answer**: Both `TeamCreateDto` and `TeamUpdateDto` enforce regular expression validation `@Pattern(regexp = "^https?://.+")`. In `TeamService.validateRepoUrl()`, URLs are verified to start with `http://` or `https://`. In Thymeleaf templates, all external links render with `target="_blank" rel="noopener noreferrer"` to prevent tab-nabbing vulnerabilities.

### Q7: How does HackHub enforce that round criteria weights equal 100%?
**Answer**: When an organizer adds a criterion in `RoundService.addCriterion()`, the running sum of weights is checked so that the total cannot exceed 100. During round activation in `RoundService.activateRound()`, the service computes `criteria.stream().mapToInt(Criterion::getWeight).sum()`. If the sum is not exactly 100%, activation is rejected.

### Q8: What prevents an organizer from modifying criteria while judges are actively evaluating?
**Answer**: In `RoundService.addCriterion()`, the method invokes `ScoreRepository.existsByRoundId(roundId)`. If any score has been recorded in that round, the criteria lock permanently and any modification attempt raises a `BusinessRuleViolationException`.

### Q9: How is the rule enforced that the final round must have exactly one panel?
**Answer**: In `RoundService.activateRound()`, the system calculates `maxRoundNumber` across all rounds for the event. If `round.getNumber() == maxRoundNumber`, it verifies `panelRepository.findByRoundId(roundId).size() == 1`. If more than one panel or zero panels exist, activation fails with a `BusinessRuleViolationException`.

### Q10: How does deterministic auto-balancing of teams work?
**Answer**: In `PanelService.autoBalanceTeams(Long eventId, Long roundId, Long currentUserId)`, eligible teams (non-disqualified teams in Round 1, or teams with `RoundResultStatus.QUALIFIED` from the previous round) are sorted deterministically by `createdAt` and `id`. The service iterates through the teams and assigns team $i$ to panel $i \pmod K$, where $K$ is the number of panels in the round, guaranteeing an even and repeatable distribution.

### Q11: How does a judge autosave scores and view live weighted totals?
**Answer**: The client-side vanilla JavaScript (`hackhub.js`) listens for input changes on `.score-input` and issues an asynchronous `fetch` POST request with CSRF headers to `/api/events/{id}/scores`. The endpoint is handled by `ApiController.submitScore()`, which calls `ScoringService.saveScore()`. The response returns JSON containing the updated score and live computed `teamWeightedTotal`, updating the judge's UI dynamically.

### Q12: Can a judge score a team that is in a different panel?
**Answer**: No. In `ScoringService.saveScore()`, the method finds the judge's panel assignment for the active round via `PanelJudgeRepository.findByPanelRoundIdAndJudgeMemberId()`. It then verifies that the team exists within that specific panel using `PanelTeamRepository.findByPanelIdAndTeamId()`. If not, an `UnauthorizedException` is thrown.

### Q13: Can a judge edit their scores after a round is closed?
**Answer**: No. `ScoringService.saveScore()` checks `round.getStatus() != RoundStatus.ACTIVE`. If the round is in `CLOSED` or `DRAFT` status, score submissions and edits are blocked.

### Q14: What validations occur before an organizer can close a round?
**Answer**: In `RoundResultService.closeRound()`, the system performs an exhaustive cross-validation: for every panel, for every judge assigned to that panel, for every non-disqualified team in that panel, and for every criterion in the round, it checks whether a score exists in `ScoreRepository`. If any score is missing, the method aggregates all missing tuples (Judge, Team, Criterion, Panel) into a detailed message and rejects the close operation.

### Q15: How are tie-breaks resolved when computing panel rankings?
**Answer**: In `RoundResultService.closeRound()`, teams within each panel are sorted with a composite comparator: primary descending by `weightedAvg`, secondary ascending by `team.getCreatedAt()` (earlier registered team wins), and tertiary ascending by `team.getId()`.

### Q16: How does qualification advancement work?
**Answer**: When a round closes, teams with `rankInPanel <= advancePerPanel` receive initial status `QUALIFIED`, while remaining teams receive `ELIMINATED`. The organizer can adjust the cutoff using `RoundResultService.advanceTopN(eventId, roundId, n, userId)` or manually toggle individual team statuses via `RoundResultService.toggleQualification()`.

### Q17: What happens to rankings and panels when a team is disqualified?
**Answer**: When `TeamService.disqualifyTeam()` is called with a mandatory reason, `team.setDisqualified(true)` is persisted. Disqualified teams are immediately excluded from panel assignments in `PanelService.assignTeamToPanel()` and `autoBalanceTeams()`. In `RoundResultService.closeRound()`, disqualified teams are assigned `RoundResultStatus.DISQUALIFIED` with `rankInPanel = null` and excluded from winners.

### Q18: What can volunteers access versus judges?
**Answer**: In `VolunteerController.volunteerSchedule()`, volunteers see a read-only list of panels and scheduled teams with check-in toggle controls. Volunteers cannot see judge scores, criteria weights, or live judging tables. `TeamService.toggleCheckIn()` allows volunteers and organizers to toggle check-in state, while participants and unauthorized users are denied access with `UnauthorizedException`.

### Q19: Who can view the leaderboard during judging versus after completion?
**Answer**: In `LeaderboardService.getLeaderboard(Long eventId, Long currentUserId)`:
- If the event is in `JUDGING`, only the event's `ORGANIZER` can view the live leaderboard (polled every 10 seconds via `/api/events/{id}/leaderboard`).
- If the event is `COMPLETED`, the leaderboard is public to all users and anonymous visitors.
- Raw judge-level score rows are never exposed; only final aggregated team weighted averages are returned.

### Q20: How are database persistence and test environments configured?
**Answer**: In `application-dev.properties`, HackHub uses H2 in file-backed mode (`jdbc:h2:file:./data/hackhub;DB_CLOSE_ON_EXIT=FALSE;AUTO_RECONNECT=TRUE`) so all data survives server restarts. In `application-test.properties`, tests run against in-memory H2 (`jdbc:h2:mem:hackhubtest`). In `application-prod.properties`, PostgreSQL is configured via environment variables. The `demo` profile initializes full demonstration seed data via `DemoDataSeeder`.
