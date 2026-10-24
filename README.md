# HackHub — Hackathon Management Platform

**Built & Engineered by**: Laasika Fogla, Divjot Uppal & Dhruvil Chawda

HackHub is an end-to-end hackathon management system where any registered user can organize, manage, and run multi-round hackathons. Built with Java 17, Spring Boot 3, Spring Security, Spring Data JPA, and Thymeleaf.

---

## Architecture & Technology Stack

- **Backend**: Java 17, Spring Boot 3.3.4 (Spring Web, Spring Security, Spring Data JPA, Spring Validation, Thymeleaf)
- **Database**:
  - Development (`dev`): H2 File-backed mode (`jdbc:h2:file:./data/hackhub`) so state persists across restarts.
  - Testing (`test`): H2 in-memory mode (`jdbc:h2:mem:hackhubtest`).
  - Production (`prod`): PostgreSQL driver & dialect.
  - Demonstration (`demo`): H2 File-backed mode with sample seed data.
- **Frontend**:
  - Hand-crafted CSS (`static/css/hackhub.css`) utilizing dark indigo design tokens.
  - Vanilla JavaScript (`static/js/hackhub.js`) for autosaving score inputs, live weighted score computation, and live leaderboard polling.
  - CDN dependencies: Lucide Icons and Chart.js.

---

## Quickstart & Setup

### Simplest Way to Run (Auto-detects Java and Maven)
Simply run the included startup script:
```bash
./run.sh
```
This automatically locates your Homebrew Java/Maven installation, ensures the `./data` directory exists, and starts the server in `demo` mode at **http://localhost:8080**.

To run with an empty development database instead:
```bash
./run.sh dev
```

### Manual Run Commands
If running manually:
```bash
export JAVA_HOME=/opt/homebrew/opt/openjdk
export PATH=$JAVA_HOME/bin:$PATH
mvn spring-boot:run -Dspring-boot.run.profiles=demo
```
Access the application at: `http://localhost:8080`

---

## Production Deployment

### Option A: 1-Click Cloud Deployment (Render / Railway)
1. Push your code to a GitHub repository.
2. In **Render** or **Railway**, create a **New Web Service** connected to your repo.
3. The platform detects the multi-stage `Dockerfile` automatically.
4. Attach a free/managed **PostgreSQL** database:
   - Set environment variable: `SPRING_PROFILES_ACTIVE=prod`
   - Render/Railway automatically injects the database credentials.
5. Your app goes live with free SSL!

### Option B: Deploy with Docker Compose
To run HackHub with production PostgreSQL on any server or VPS:
```bash
docker compose up -d --build
```
This builds the Spring Boot container and starts a persistent PostgreSQL 16 database.

### Option C: Standalone JAR on Ubuntu / AWS EC2
```bash
mvn clean package -DskipTests
java -jar -Dspring.profiles.active=prod target/hackhub-1.0.0.jar
```

---

## Demo Credentials

All demo accounts share the password: `Password123!`

| Role | Name | Email | Event Access |
|---|---|---|---|
| **Organizer 1** | Sarah Connor | `org1@hackhub.dev` | AI Innovations Hackathon 2026 (Owner) |
| **Organizer 2** | John Doe | `org2@hackhub.dev` | Sustainable Future Techathon (Owner) |
| **Judge 1** | Dr. Alan Turing | `judge1@hackhub.dev` | Panel Alpha (Round 1) |
| **Judge 2** | Ada Lovelace | `judge2@hackhub.dev` | Panel Alpha (Round 1) |
| **Judge 3** | Grace Hopper | `judge3@hackhub.dev` | Panel Beta (Round 1) |
| **Judge 4** | Claude Shannon | `judge4@hackhub.dev` | Panel Beta (Round 1) |
| **Volunteer 1** | Linus Torvalds | `volunteer1@hackhub.dev` | AI Innovations (Check-In Desk) |
| **Volunteer 2** | Margaret Hamilton | `volunteer2@hackhub.dev` | AI Innovations (Check-In Desk) |
| **Participant 1** | Participant 1 | `p1@hackhub.dev` | Team "Neural Matrix" (Creator) |
| **Participant 3** | Participant 3 | `p3@hackhub.dev` | Team "Quantum Leap" (Creator) |
| **Participant 5** | Participant 5 | `p5@hackhub.dev` | Team "Cyber Sentinels" (Creator) |
| **Participant 7** | Participant 7 | `p7@hackhub.dev` | Team "Eco Pulse" (Creator) |
| **Participant 9** | Participant 9 | `p9@hackhub.dev` | Team "Data Forge" (Creator) |
| **Participant 11** | Participant 11 | `p11@hackhub.dev` | Team "Shadow Rogue" (Disqualified) |

---

## Route Overview

See [`docs/ROUTES.md`](file:///Users/Laasika/Codes/projects/Hack/docs/ROUTES.md) for the exact contract mapping HTTP methods, URI paths, authorized roles, and templates.
