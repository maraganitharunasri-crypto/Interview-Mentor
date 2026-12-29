-- Interview Mentor - MySQL 8+ Database Schema
-- Create database and switch to it
CREATE DATABASE IF NOT EXISTS interview_mentor
    CHARACTER SET utf8mb4
    COLLATE utf8mb4_unicode_ci;

USE interview_mentor;

-- 1. Users (Students)
CREATE TABLE IF NOT EXISTS users (
    id              BIGINT AUTO_INCREMENT PRIMARY KEY,
    full_name       VARCHAR(120) NOT NULL,
    email           VARCHAR(160) NOT NULL UNIQUE,
    password_hash   VARCHAR(255) NOT NULL,
    password_salt   VARCHAR(128) NOT NULL,
    target_role     VARCHAR(120) NOT NULL DEFAULT 'Software Engineer',
    experience_level VARCHAR(40) NOT NULL DEFAULT 'Junior',
    daily_goal      INT NOT NULL DEFAULT 3,
    created_at      DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    last_login_at   DATETIME NULL,
    INDEX idx_users_email (email)
) ENGINE=InnoDB;

-- 2. Auth Sessions
CREATE TABLE IF NOT EXISTS auth_sessions (
    token           VARCHAR(128) PRIMARY KEY,
    user_id         BIGINT NOT NULL,
    expires_at      DATETIME NOT NULL,
    created_at      DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT fk_sessions_user FOREIGN KEY (user_id) REFERENCES users(id) ON DELETE CASCADE,
    INDEX idx_sessions_user (user_id),
    INDEX idx_sessions_expires (expires_at)
) ENGINE=InnoDB;

-- 3. Technical Interview Questions
CREATE TABLE IF NOT EXISTS questions (
    id                BIGINT AUTO_INCREMENT PRIMARY KEY,
    slug              VARCHAR(140) NOT NULL UNIQUE,
    title             VARCHAR(220) NOT NULL,
    category          VARCHAR(80) NOT NULL,
    difficulty        ENUM('Easy', 'Medium', 'Hard') NOT NULL,
    prompt            TEXT NOT NULL,
    ideal_answer      MEDIUMTEXT NOT NULL,
    code_snippet      TEXT NULL,
    code_language     VARCHAR(40) NULL,
    key_points_json   TEXT NOT NULL,
    follow_up         TEXT NULL,
    tags_json         TEXT NOT NULL,
    estimated_minutes INT NOT NULL DEFAULT 5,
    created_at        DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    INDEX idx_questions_category (category),
    INDEX idx_questions_difficulty (difficulty)
) ENGINE=InnoDB;

-- 4. User Question Progress (mastered / review / bookmarks / notes)
CREATE TABLE IF NOT EXISTS user_question_progress (
    id               BIGINT AUTO_INCREMENT PRIMARY KEY,
    user_id          BIGINT NOT NULL,
    question_id      BIGINT NOT NULL,
    status           ENUM('unseen', 'review', 'mastered') NOT NULL DEFAULT 'unseen',
    is_bookmarked    BOOLEAN NOT NULL DEFAULT FALSE,
    personal_note    TEXT NULL,
    times_practiced  INT NOT NULL DEFAULT 0,
    last_score       INT NULL,
    updated_at       DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    UNIQUE KEY uk_user_question (user_id, question_id),
    CONSTRAINT fk_uqp_user FOREIGN KEY (user_id) REFERENCES users(id) ON DELETE CASCADE,
    CONSTRAINT fk_uqp_question FOREIGN KEY (question_id) REFERENCES questions(id) ON DELETE CASCADE,
    INDEX idx_uqp_user_status (user_id, status),
    INDEX idx_uqp_user_bookmarked (user_id, is_bookmarked)
) ENGINE=InnoDB;

-- 5. Mock Interview Sessions
CREATE TABLE IF NOT EXISTS mock_interviews (
    id                BIGINT AUTO_INCREMENT PRIMARY KEY,
    user_id           BIGINT NOT NULL,
    category          VARCHAR(80) NOT NULL DEFAULT 'All',
    difficulty        VARCHAR(40) NOT NULL DEFAULT 'Mixed',
    question_count    INT NOT NULL,
    time_limit_sec    INT NOT NULL DEFAULT 0,
    total_duration_sec INT NOT NULL DEFAULT 0,
    overall_score     INT NOT NULL DEFAULT 0,
    grade             VARCHAR(20) NOT NULL DEFAULT 'In Progress',
    summary_feedback  TEXT NULL,
    status            ENUM('in_progress', 'completed') NOT NULL DEFAULT 'in_progress',
    question_ids_json TEXT NULL,
    started_at        DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    completed_at      DATETIME NULL,
    CONSTRAINT fk_mock_user FOREIGN KEY (user_id) REFERENCES users(id) ON DELETE CASCADE,
    INDEX idx_mock_user_started (user_id, started_at)
) ENGINE=InnoDB;

-- 6. Mock Interview Answers
CREATE TABLE IF NOT EXISTS mock_interview_answers (
    id                   BIGINT AUTO_INCREMENT PRIMARY KEY,
    session_id           BIGINT NOT NULL,
    question_id          BIGINT NOT NULL,
    position_index       INT NOT NULL,
    user_answer          MEDIUMTEXT NULL,
    score                INT NOT NULL DEFAULT 0,
    concept_score        INT NOT NULL DEFAULT 0,
    structure_score      INT NOT NULL DEFAULT 0,
    matched_points_json  TEXT NOT NULL,
    missed_points_json   TEXT NOT NULL,
    feedback             TEXT NULL,
    time_spent_sec       INT NOT NULL DEFAULT 0,
    skipped              BOOLEAN NOT NULL DEFAULT FALSE,
    answered_at          DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    UNIQUE KEY uk_session_question (session_id, question_id),
    CONSTRAINT fk_mia_session FOREIGN KEY (session_id) REFERENCES mock_interviews(id) ON DELETE CASCADE,
    CONSTRAINT fk_mia_question FOREIGN KEY (question_id) REFERENCES questions(id) ON DELETE CASCADE,
    INDEX idx_mia_session (session_id)
) ENGINE=InnoDB;

-- 7. Daily Activity Log (for streaks and charts)
CREATE TABLE IF NOT EXISTS activity_log (
    id             BIGINT AUTO_INCREMENT PRIMARY KEY,
    user_id        BIGINT NOT NULL,
    activity_date  DATE NOT NULL,
    activity_type  VARCHAR(40) NOT NULL,
    score          INT NULL,
    detail         VARCHAR(255) NULL,
    created_at     DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT fk_activity_user FOREIGN KEY (user_id) REFERENCES users(id) ON DELETE CASCADE,
    INDEX idx_activity_user_date (user_id, activity_date)
) ENGINE=InnoDB;
