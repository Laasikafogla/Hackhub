# HackHub Route Specifications

This document defines all routes for HackHub. Controllers strictly adhere to these paths, HTTP methods, access roles, and response formats.

---

## 1. Authentication & Account Routes

| Method | Path | Required Role | Response Type | Description |
|---|---|---|---|---|
| `GET` | `/` | Anonymous / Any | Template: `index` | Public landing page showing active hackathons with real data and CTAs |
| `GET` | `/register` | Anonymous | Template: `auth/register` | User registration page with email, name, password |
| `POST` | `/register` | Anonymous | Redirect: `/login` (or template on error) | Process registration, BCrypt password hashing |
| `GET` | `/login` | Anonymous | Template: `auth/login` | Session login form |
| `POST` | `/login` | Anonymous | Redirect (Spring Security) | Authenticate user credentials |
| `POST` | `/logout` | Authenticated | Redirect: `/login?logout` | Invalidate session |
| `GET` | `/my-events` | Authenticated | Template: `events/my-events` | Dashboard of events user organizes, judges, volunteers, or participates in |

---

## 2. Event Lifecycle & Management Routes

| Method | Path | Required Role | Response Type | Description |
|---|---|---|---|---|
| `GET` | `/events/new` | Authenticated | Template: `events/create` | Event creation form |
| `POST` | `/events` | Authenticated | Redirect: `/events/{id}/manage` | Create new event, assign creator as ORGANIZER |
| `GET` | `/events/{id}` | Anonymous / Any | Template: `events/detail` | Public event details, registration status, actions |
| `GET` | `/events/{id}/edit` | ORGANIZER | Template: `events/edit` | Edit event details form |
| `POST` | `/events/{id}/edit` | ORGANIZER | Redirect: `/events/{id}/manage` | Update event title and description |
| `POST` | `/events/{id}/status` | ORGANIZER | Redirect: `/events/{id}/manage` | Advance event status (DRAFT -> REGISTRATION_OPEN -> JUDGING -> COMPLETED) |
| `GET` | `/events/{id}/manage` | ORGANIZER | Template: `events/manage` | Unified management dashboard with tabs (Overview, Teams, Judges & Volunteers, Rounds & Criteria, Panels, Results) |

---

## 3. Team Management Routes

| Method | Path | Required Role | Response Type | Description |
|---|---|---|---|---|
| `GET` | `/events/{id}/teams/new` | Authenticated | Template: `teams/register` | Register a new team for an open event |
| `POST` | `/events/{id}/teams` | Authenticated | Redirect: `/events/{id}/teams/{teamId}` | Create team with members, project info, repo URL |
| `GET` | `/events/{id}/teams/{teamId}` | Anonymous / Any | Template: `teams/detail` | View team details, members, project, check-in, disqualification badge |
| `GET` | `/events/{id}/teams/{teamId}/edit` | Team Creator / ORGANIZER | Template: `teams/edit` | Edit team form (allowed only before JUDGING) |
| `POST` | `/events/{id}/teams/{teamId}/edit` | Team Creator / ORGANIZER | Redirect: `/events/{id}/teams/{teamId}` | Update team information |
| `POST` | `/events/{id}/teams/{teamId}/disqualify` | ORGANIZER | Redirect: `/events/{id}/manage?tab=teams` | Disqualify team with mandatory reason |
| `POST` | `/events/{id}/teams/{teamId}/reinstate` | ORGANIZER | Redirect: `/events/{id}/manage?tab=teams` | Reinstate disqualified team |
| `POST` | `/events/{id}/teams/{teamId}/check-in` | VOLUNTEER / ORGANIZER | Redirect: `/events/{id}/volunteer` | Check-in / check-out team toggle |

---

## 4. Members (Judges & Volunteers) Routes

| Method | Path | Required Role | Response Type | Description |
|---|---|---|---|---|
| `POST` | `/events/{id}/members` | ORGANIZER | Redirect: `/events/{id}/manage?tab=members` | Add judge or volunteer by existing user email |
| `POST` | `/events/{id}/members/{memberId}/remove` | ORGANIZER | Redirect: `/events/{id}/manage?tab=members` | Remove an event member |

---

## 5. Rounds & Criteria Routes

| Method | Path | Required Role | Response Type | Description |
|---|---|---|---|---|
| `POST` | `/events/{id}/rounds` | ORGANIZER | Redirect: `/events/{id}/manage?tab=rounds` | Create round (1-5 rounds limit) |
| `POST` | `/events/{id}/rounds/{roundId}/activate` | ORGANIZER | Redirect: `/events/{id}/manage?tab=rounds` | Activate round (enforces single panel if final round, weights = 100) |
| `POST` | `/events/{id}/rounds/{roundId}/close` | ORGANIZER | Redirect: `/events/{id}/manage?tab=rounds` | Close round (validates all judges scored all teams, computes results) |
| `POST` | `/events/{id}/rounds/{roundId}/criteria` | ORGANIZER | Redirect: `/events/{id}/manage?tab=rounds` | Add criterion to round (locked once first score saved) |

---

## 6. Panels & Assignments Routes

| Method | Path | Required Role | Response Type | Description |
|---|---|---|---|---|
| `POST` | `/events/{id}/rounds/{roundId}/panels` | ORGANIZER | Redirect: `/events/{id}/manage?tab=panels` | Create panel for a round |
| `POST` | `/events/{id}/rounds/{roundId}/panels/{panelId}/judges` | ORGANIZER | Redirect: `/events/{id}/manage?tab=panels` | Assign judge to panel |
| `POST` | `/events/{id}/rounds/{roundId}/panels/{panelId}/judges/{judgeMemberId}/remove` | ORGANIZER | Redirect: `/events/{id}/manage?tab=panels` | Remove judge from panel |
| `POST` | `/events/{id}/rounds/{roundId}/panels/{panelId}/teams` | ORGANIZER | Redirect: `/events/{id}/manage?tab=panels` | Assign qualified team to panel |
| `POST` | `/events/{id}/rounds/{roundId}/panels/{panelId}/teams/{teamId}/remove` | ORGANIZER | Redirect: `/events/{id}/manage?tab=panels` | Remove team from panel |
| `POST` | `/events/{id}/rounds/{roundId}/auto-balance` | ORGANIZER | Redirect: `/events/{id}/manage?tab=panels` | Deterministic round-robin team distribution across panels |

---

## 7. Results & Qualification Routes

| Method | Path | Required Role | Response Type | Description |
|---|---|---|---|---|
| `POST` | `/events/{id}/rounds/{roundId}/advance` | ORGANIZER | Redirect: `/events/{id}/manage?tab=results` | Advance top N per panel |
| `POST` | `/events/{id}/rounds/{roundId}/results/{resultId}/toggle` | ORGANIZER | Redirect: `/events/{id}/manage?tab=results` | Manually toggle QUALIFIED / ELIMINATED status |

---

## 8. Role-Specific Workspace Routes

| Method | Path | Required Role | Response Type | Description |
|---|---|---|---|---|
| `GET` | `/events/{id}/judge` | JUDGE | Template: `judge/workspace` | Judge workspace: view active round panel teams, criteria, enter/edit scores |
| `GET` | `/events/{id}/volunteer` | VOLUNTEER | Template: `volunteer/schedule` | Volunteer schedule: read-only panel teams list, toggle check-ins |
| `GET` | `/events/{id}/leaderboard` | Public (COMPLETED) / ORGANIZER (JUDGING) | Template: `events/leaderboard` | Leaderboard: top-3 podium, rankings, summary, Chart.js chart |

---

## 9. Async JSON API Routes (`/api/**`)

| Method | Path | Required Role | Response Type | Description |
|---|---|---|---|---|
| `POST` | `/api/events/{id}/scores` | JUDGE | JSON | Autosave criterion score, returns live computed weighted score |
| `GET` | `/api/events/{id}/leaderboard` | Public (COMPLETED) / ORGANIZER (JUDGING) | JSON | Polling endpoint for live leaderboard updates |
| `POST` | `/api/events/{id}/teams/{teamId}/check-in` | VOLUNTEER / ORGANIZER | JSON | Toggle check-in status asynchronously |

---

## 10. Error Handling Routes

| Method | Path | Required Role | Response Type | Description |
|---|---|---|---|---|
| `GET` | `/error/403` | Any | Template: `error/403` | 403 Forbidden page |
| `GET` | `/error/404` | Any | Template: `error/404` | 404 Not Found page |
| `GET` | `/error/500` | Any | Template: `error/500` | 500 Server Error page |
