# Interview Mentor — Technical Interview Preparation Trainer

A complete full-stack web application built with **Java 21**, **MySQL 8+**, and **HTML / CSS / JavaScript** to help students prepare for technical software engineering interviews.

## Features

- **Authentication (Login & Registration)**: Secure `PBKDF2WithHmacSHA256` salted password hashing, session cookies (`HttpOnly; SameSite=Lax`) + bearer token auth, password strength indicator, and a pre-seeded demo student account.
- **Student Dashboard**: Readiness score ring, KPI cards (Mastered, Average Mock Score, Streak, Daily Goal), 7-day activity chart, topic mastery bars, recommended next questions, and recent mock history.
- **Technical Question Bank (48 Curated Questions)**: 6 core tracks (`Data Structures & Algorithms`, `Java & OOP`, `SQL & Databases`, `System Design`, `Web & APIs`, `OS & Networking`) with search, category/difficulty/status filters, code snippets with copy button, key talking points, follow-up prompts, bookmarks, mastery tracking, and personal study notes.
- **Timed Mock Interview Studio**: Configure track, difficulty, question count (3/5/8), and per-question timer. Answers are graded immediately by the pure-Java `AnswerEvaluator` rubric engine (concept coverage + structure/depth), with model answer comparison and saved full scorecards.
- **Progress Tracking & Analytics**: Score trend line chart, difficulty mastery breakdown, 14-day consistency heatmap, category mastery matrix, full mock history, activity feed, and one-click CSV report export.
- **Light & Dark Themes**: Responsive design across desktop, tablet, and mobile.

## Quick Start (Zero Build Tools Required — Uses Java 21)

```powershell
cd C:\Users\marag\OneDrive\Desktop\InterviewMentor
.\run.ps1
```

Or double-click `run.bat`. Then open **http://127.0.0.1:8080** in your browser.

### Demo Account
- **Email**: `alex@interviewmentor.dev`
- **Password**: `Password123!`

You can also register a brand-new student account directly on the sign-in screen.

## Connecting to Live MySQL 8+

The backend includes full MySQL JDBC support (`MySqlRepository.java`) and schema (`database/schema.sql`). By default, `db.mode=auto` in `config/db.properties` attempts to connect to MySQL first and automatically falls back to the persistent local JSON store (`data/interview_mentor_store.json`) when the MySQL JDBC driver or server isn't installed yet.

To run against MySQL:
1. Install and start **MySQL 8+**.
2. Optionally run `database/schema.sql` (the Java backend also creates the database, tables, and seeds all 48 questions automatically on startup).
3. Download **`mysql-connector-j-8.4.0.jar`** into `lib/` (see `lib/README.txt`), **or** run via Maven (`mvn compile exec:java`).
4. Update `db.user` and `db.password` in `config/db.properties` (or set `IM_DB_USER` / `IM_DB_PASSWORD` env vars).

## Project Structure

```text
InterviewMentor/
├── config/db.properties             # Database & HTTP server configuration
├── database/schema.sql              # Complete MySQL 8+ normalized schema
├── lib/                             # Place mysql-connector-j JAR here (no-Maven mode)
├── pom.xml                          # Maven project descriptor (Java 21 + MySQL Connector/J)
├── run.ps1 / run.bat                # One-command compile & launch scripts
├── src/main/java/com/interviewmentor/
│   ├── Main.java                    # Application entry point
│   ├── db/                          # AppRepository, MySqlRepository, LocalFileRepository, RepositoryFactory
│   ├── model/                       # User, Question, UserQuestionProgress, MockInterview*, ActivityEntry
│   ├── server/ApiServer.java        # Java HTTP server, REST API router & static file server
│   ├── service/                     # QuestionBankSeed (48 Q&As), AnswerEvaluator, AnalyticsService, DemoDataSeeder
│   └── util/                        # Config, JsonUtil, PasswordUtil
└── src/main/resources/public/       # index.html, styles.css, app.js
```

## REST API Endpoints

| Method | Endpoint | Purpose |
|---|---|---|
| `GET` | `/api/health` | Server health, DB backend mode, question count |
| `POST` | `/api/auth/register` | Register a new student |
| `POST` | `/api/auth/login` | Sign in and start session |
| `POST` | `/api/auth/logout` | End session |
| `GET` | `/api/auth/me` | Current user profile |
| `PUT` | `/api/auth/profile` | Update name, target role, level, daily goal |
| `GET` | `/api/dashboard` | Dashboard KPIs, mastery, weekly activity, recommendations |
| `GET` | `/api/questions` | List/filter questions with user progress |
| `PUT` | `/api/questions/{id}/progress` | Update status, bookmark, or personal note |
| `POST` | `/api/mock-interviews` | Start a new mock interview session |
| `GET` | `/api/mock-interviews` | List user's mock sessions |
| `GET` | `/api/mock-interviews/{id}` | Fetch session details & scorecard |
| `POST` | `/api/mock-interviews/{id}/answers` | Submit & evaluate an answer |
| `POST` | `/api/mock-interviews/{id}/complete` | Finalize session & compute overall grade |
| `DELETE` | `/api/mock-interviews/{id}` | Delete a mock session |
| `GET` | `/api/progress` | Detailed progress analytics & score trend |
| `GET` | `/api/progress/export` | Download CSV progress report |
