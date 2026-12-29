package com.interviewmentor.db;

import com.interviewmentor.model.*;
import com.interviewmentor.service.QuestionBankSeed;
import com.interviewmentor.util.Config;
import com.interviewmentor.util.JsonUtil;

import java.sql.*;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.*;

/**
 * Production MySQL 8+ repository implemented with JDBC PreparedStatements.
 * Automatically creates the database, tables, and seeds technical questions on first startup.
 */
public class MySqlRepository implements AppRepository {

    private final Config config;

    public MySqlRepository(Config config) {
        this.config = config;
    }

    @Override
    public String backendMode() {
        return "mysql";
    }

    @Override
    public String backendDescription() {
        return "MySQL (" + config.dbHost() + ":" + config.dbPort() + "/" + config.dbName() + ")";
    }

    @Override
    public boolean isHealthy() {
        try (Connection conn = openConnection();
             Statement stmt = conn.createStatement();
             ResultSet rs = stmt.executeQuery("SELECT 1")) {
            return rs.next();
        } catch (SQLException e) {
            return false;
        }
    }

    public Connection openConnection() throws SQLException {
        return DriverManager.getConnection(config.jdbcUrl(), config.dbUser(), config.dbPassword());
    }

    @Override
    public void initialize() {
        ensureDatabaseExists();
        createTablesIfMissing();
        seedQuestionsIfEmpty();
    }

    private void ensureDatabaseExists() {
        String dbName = config.dbName();
        if (!dbName.matches("[a-zA-Z0-9_]+")) {
            throw new IllegalArgumentException("Invalid database name: " + dbName);
        }
        try (Connection conn = DriverManager.getConnection(config.jdbcBaseUrl(), config.dbUser(), config.dbPassword());
             Statement stmt = conn.createStatement()) {
            stmt.executeUpdate("CREATE DATABASE IF NOT EXISTS `" + dbName
                    + "` CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci");
        } catch (SQLException e) {
            throw new RuntimeException("Unable to connect to MySQL server: " + e.getMessage(), e);
        }
    }

    private void createTablesIfMissing() {
        List<String> ddl = List.of(
                """
                CREATE TABLE IF NOT EXISTS users (
                    id BIGINT AUTO_INCREMENT PRIMARY KEY,
                    full_name VARCHAR(120) NOT NULL,
                    email VARCHAR(160) NOT NULL UNIQUE,
                    password_hash VARCHAR(255) NOT NULL,
                    password_salt VARCHAR(128) NOT NULL,
                    target_role VARCHAR(120) NOT NULL DEFAULT 'Software Engineer',
                    experience_level VARCHAR(40) NOT NULL DEFAULT 'Junior',
                    daily_goal INT NOT NULL DEFAULT 3,
                    created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
                    last_login_at DATETIME NULL,
                    INDEX idx_users_email (email)
                ) ENGINE=InnoDB
                """,
                """
                CREATE TABLE IF NOT EXISTS auth_sessions (
                    token VARCHAR(128) PRIMARY KEY,
                    user_id BIGINT NOT NULL,
                    expires_at DATETIME NOT NULL,
                    created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
                    CONSTRAINT fk_sessions_user FOREIGN KEY (user_id) REFERENCES users(id) ON DELETE CASCADE,
                    INDEX idx_sessions_user (user_id),
                    INDEX idx_sessions_expires (expires_at)
                ) ENGINE=InnoDB
                """,
                """
                CREATE TABLE IF NOT EXISTS questions (
                    id BIGINT AUTO_INCREMENT PRIMARY KEY,
                    slug VARCHAR(140) NOT NULL UNIQUE,
                    title VARCHAR(220) NOT NULL,
                    category VARCHAR(80) NOT NULL,
                    difficulty ENUM('Easy', 'Medium', 'Hard') NOT NULL,
                    prompt TEXT NOT NULL,
                    ideal_answer MEDIUMTEXT NOT NULL,
                    code_snippet TEXT NULL,
                    code_language VARCHAR(40) NULL,
                    key_points_json TEXT NOT NULL,
                    follow_up TEXT NULL,
                    tags_json TEXT NOT NULL,
                    estimated_minutes INT NOT NULL DEFAULT 5,
                    created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
                    INDEX idx_questions_category (category),
                    INDEX idx_questions_difficulty (difficulty)
                ) ENGINE=InnoDB
                """,
                """
                CREATE TABLE IF NOT EXISTS user_question_progress (
                    id BIGINT AUTO_INCREMENT PRIMARY KEY,
                    user_id BIGINT NOT NULL,
                    question_id BIGINT NOT NULL,
                    status ENUM('unseen', 'review', 'mastered') NOT NULL DEFAULT 'unseen',
                    is_bookmarked BOOLEAN NOT NULL DEFAULT FALSE,
                    personal_note TEXT NULL,
                    times_practiced INT NOT NULL DEFAULT 0,
                    last_score INT NULL,
                    updated_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
                    UNIQUE KEY uk_user_question (user_id, question_id),
                    CONSTRAINT fk_uqp_user FOREIGN KEY (user_id) REFERENCES users(id) ON DELETE CASCADE,
                    CONSTRAINT fk_uqp_question FOREIGN KEY (question_id) REFERENCES questions(id) ON DELETE CASCADE
                ) ENGINE=InnoDB
                """,
                """
                CREATE TABLE IF NOT EXISTS mock_interviews (
                    id BIGINT AUTO_INCREMENT PRIMARY KEY,
                    user_id BIGINT NOT NULL,
                    category VARCHAR(80) NOT NULL DEFAULT 'All',
                    difficulty VARCHAR(40) NOT NULL DEFAULT 'Mixed',
                    question_count INT NOT NULL,
                    time_limit_sec INT NOT NULL DEFAULT 0,
                    total_duration_sec INT NOT NULL DEFAULT 0,
                    overall_score INT NOT NULL DEFAULT 0,
                    grade VARCHAR(20) NOT NULL DEFAULT 'In Progress',
                    summary_feedback TEXT NULL,
                    status ENUM('in_progress', 'completed') NOT NULL DEFAULT 'in_progress',
                    question_ids_json TEXT NULL,
                    started_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
                    completed_at DATETIME NULL,
                    CONSTRAINT fk_mock_user FOREIGN KEY (user_id) REFERENCES users(id) ON DELETE CASCADE,
                    INDEX idx_mock_user_started (user_id, started_at)
                ) ENGINE=InnoDB
                """,
                """
                CREATE TABLE IF NOT EXISTS mock_interview_answers (
                    id BIGINT AUTO_INCREMENT PRIMARY KEY,
                    session_id BIGINT NOT NULL,
                    question_id BIGINT NOT NULL,
                    position_index INT NOT NULL,
                    user_answer MEDIUMTEXT NULL,
                    score INT NOT NULL DEFAULT 0,
                    concept_score INT NOT NULL DEFAULT 0,
                    structure_score INT NOT NULL DEFAULT 0,
                    matched_points_json TEXT NOT NULL,
                    missed_points_json TEXT NOT NULL,
                    feedback TEXT NULL,
                    time_spent_sec INT NOT NULL DEFAULT 0,
                    skipped BOOLEAN NOT NULL DEFAULT FALSE,
                    answered_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
                    UNIQUE KEY uk_session_question (session_id, question_id),
                    CONSTRAINT fk_mia_session FOREIGN KEY (session_id) REFERENCES mock_interviews(id) ON DELETE CASCADE,
                    CONSTRAINT fk_mia_question FOREIGN KEY (question_id) REFERENCES questions(id) ON DELETE CASCADE
                ) ENGINE=InnoDB
                """,
                """
                CREATE TABLE IF NOT EXISTS activity_log (
                    id BIGINT AUTO_INCREMENT PRIMARY KEY,
                    user_id BIGINT NOT NULL,
                    activity_date DATE NOT NULL,
                    activity_type VARCHAR(40) NOT NULL,
                    score INT NULL,
                    detail VARCHAR(255) NULL,
                    created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
                    CONSTRAINT fk_activity_user FOREIGN KEY (user_id) REFERENCES users(id) ON DELETE CASCADE,
                    INDEX idx_activity_user_date (user_id, activity_date)
                ) ENGINE=InnoDB
                """
        );
        try (Connection conn = openConnection(); Statement stmt = conn.createStatement()) {
            for (String sql : ddl) {
                stmt.executeUpdate(sql);
            }
        } catch (SQLException e) {
            throw new RuntimeException("Failed initializing MySQL schema: " + e.getMessage(), e);
        }
    }

    private void seedQuestionsIfEmpty() {
        if (countQuestions() > 0) return;
        String sql = """
                INSERT IGNORE INTO questions
                (slug, title, category, difficulty, prompt, ideal_answer, code_snippet, code_language,
                 key_points_json, follow_up, tags_json, estimated_minutes)
                VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)
                """;
        try (Connection conn = openConnection(); PreparedStatement ps = conn.prepareStatement(sql)) {
            for (Question q : QuestionBankSeed.buildQuestions()) {
                ps.setString(1, q.slug);
                ps.setString(2, q.title);
                ps.setString(3, q.category);
                ps.setString(4, q.difficulty);
                ps.setString(5, q.prompt);
                ps.setString(6, q.idealAnswer);
                ps.setString(7, q.codeSnippet);
                ps.setString(8, q.codeLanguage);
                ps.setString(9, JsonUtil.stringify(q.keyPoints));
                ps.setString(10, q.followUp);
                ps.setString(11, JsonUtil.stringify(q.tags));
                ps.setInt(12, q.estimatedMinutes);
                ps.addBatch();
            }
            ps.executeBatch();
        } catch (SQLException e) {
            throw new RuntimeException("Failed seeding MySQL questions: " + e.getMessage(), e);
        }
    }

    @Override
    public Optional<User> findUserByEmail(String email) {
        String sql = "SELECT * FROM users WHERE LOWER(email) = LOWER(?) LIMIT 1";
        try (Connection conn = openConnection(); PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, email.trim());
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() ? Optional.of(mapUser(rs)) : Optional.empty();
            }
        } catch (SQLException e) {
            throw new RuntimeException("Database error querying user by email", e);
        }
    }

    @Override
    public Optional<User> findUserById(long userId) {
        String sql = "SELECT * FROM users WHERE id = ? LIMIT 1";
        try (Connection conn = openConnection(); PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setLong(1, userId);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() ? Optional.of(mapUser(rs)) : Optional.empty();
            }
        } catch (SQLException e) {
            throw new RuntimeException("Database error querying user by id", e);
        }
    }

    @Override
    public User createUser(User user) {
        String sql = """
                INSERT INTO users (full_name, email, password_hash, password_salt, target_role, experience_level, daily_goal)
                VALUES (?, ?, ?, ?, ?, ?, ?)
                """;
        try (Connection conn = openConnection();
             PreparedStatement ps = conn.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {
            ps.setString(1, user.fullName);
            ps.setString(2, user.email.trim().toLowerCase(Locale.ROOT));
            ps.setString(3, user.passwordHash);
            ps.setString(4, user.passwordSalt);
            ps.setString(5, user.targetRole);
            ps.setString(6, user.experienceLevel);
            ps.setInt(7, user.dailyGoal);
            ps.executeUpdate();
            try (ResultSet keys = ps.getGeneratedKeys()) {
                if (keys.next()) {
                    return findUserById(keys.getLong(1)).orElseThrow();
                }
            }
            throw new RuntimeException("No generated key returned for user");
        } catch (SQLException e) {
            throw new RuntimeException("Failed creating user: " + e.getMessage(), e);
        }
    }

    @Override
    public User updateUserProfile(long userId, String fullName, String targetRole, String experienceLevel, int dailyGoal) {
        String sql = "UPDATE users SET full_name = ?, target_role = ?, experience_level = ?, daily_goal = ? WHERE id = ?";
        try (Connection conn = openConnection(); PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, fullName);
            ps.setString(2, targetRole);
            ps.setString(3, experienceLevel);
            ps.setInt(4, dailyGoal);
            ps.setLong(5, userId);
            ps.executeUpdate();
            return findUserById(userId).orElseThrow();
        } catch (SQLException e) {
            throw new RuntimeException("Failed updating profile", e);
        }
    }

    @Override
    public void updateLastLogin(long userId) {
        try (Connection conn = openConnection();
             PreparedStatement ps = conn.prepareStatement("UPDATE users SET last_login_at = UTC_TIMESTAMP() WHERE id = ?")) {
            ps.setLong(1, userId);
            ps.executeUpdate();
        } catch (SQLException ignored) {}
    }

    @Override
    public void createSession(String token, long userId, String expiresAtIso) {
        String sql = "INSERT INTO auth_sessions (token, user_id, expires_at) VALUES (?, ?, ?)";
        try (Connection conn = openConnection(); PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, token);
            ps.setLong(2, userId);
            ps.setTimestamp(3, Timestamp.from(Instant.parse(expiresAtIso)));
            ps.executeUpdate();
        } catch (SQLException e) {
            throw new RuntimeException("Failed creating auth session", e);
        }
    }

    @Override
    public Optional<User> findUserBySessionToken(String token) {
        String sql = """
                SELECT u.* FROM auth_sessions s
                JOIN users u ON u.id = s.user_id
                WHERE s.token = ? AND s.expires_at > UTC_TIMESTAMP()
                LIMIT 1
                """;
        try (Connection conn = openConnection(); PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, token);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() ? Optional.of(mapUser(rs)) : Optional.empty();
            }
        } catch (SQLException e) {
            throw new RuntimeException("Failed resolving session", e);
        }
    }

    @Override
    public void deleteSession(String token) {
        try (Connection conn = openConnection();
             PreparedStatement ps = conn.prepareStatement("DELETE FROM auth_sessions WHERE token = ?")) {
            ps.setString(1, token);
            ps.executeUpdate();
        } catch (SQLException ignored) {}
    }

    @Override
    public List<Question> listAllQuestions() {
        List<Question> list = new ArrayList<>();
        try (Connection conn = openConnection();
             PreparedStatement ps = conn.prepareStatement("SELECT * FROM questions ORDER BY id ASC");
             ResultSet rs = ps.executeQuery()) {
            while (rs.next()) {
                list.add(mapQuestion(rs));
            }
        } catch (SQLException e) {
            throw new RuntimeException("Failed loading questions", e);
        }
        return list;
    }

    @Override
    public Optional<Question> findQuestionById(long questionId) {
        try (Connection conn = openConnection();
             PreparedStatement ps = conn.prepareStatement("SELECT * FROM questions WHERE id = ? LIMIT 1")) {
            ps.setLong(1, questionId);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() ? Optional.of(mapQuestion(rs)) : Optional.empty();
            }
        } catch (SQLException e) {
            throw new RuntimeException("Failed loading question", e);
        }
    }

    @Override
    public long countQuestions() {
        try (Connection conn = openConnection();
             Statement stmt = conn.createStatement();
             ResultSet rs = stmt.executeQuery("SELECT COUNT(*) FROM questions")) {
            return rs.next() ? rs.getLong(1) : 0;
        } catch (SQLException e) {
            throw new RuntimeException("Failed counting questions", e);
        }
    }

    @Override
    public Map<Long, UserQuestionProgress> getProgressMapForUser(long userId) {
        Map<Long, UserQuestionProgress> map = new LinkedHashMap<>();
        String sql = "SELECT * FROM user_question_progress WHERE user_id = ?";
        try (Connection conn = openConnection(); PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setLong(1, userId);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    UserQuestionProgress p = new UserQuestionProgress();
                    p.userId = rs.getLong("user_id");
                    p.questionId = rs.getLong("question_id");
                    p.status = rs.getString("status");
                    p.bookmarked = rs.getBoolean("is_bookmarked");
                    p.personalNote = rs.getString("personal_note");
                    p.timesPracticed = rs.getInt("times_practiced");
                    int sc = rs.getInt("last_score");
                    p.lastScore = rs.wasNull() ? null : sc;
                    p.updatedAt = toIso(rs.getTimestamp("updated_at"));
                    map.put(p.questionId, p);
                }
            }
        } catch (SQLException e) {
            throw new RuntimeException("Failed loading user progress", e);
        }
        return map;
    }

    @Override
    public UserQuestionProgress upsertQuestionProgress(
            long userId, long questionId, String status, Boolean bookmarked,
            String personalNote, Integer lastScore, boolean incrementPractice
    ) {
        UserQuestionProgress cur = getProgressMapForUser(userId).getOrDefault(questionId, new UserQuestionProgress());
        cur.userId = userId;
        cur.questionId = questionId;
        if (status != null) cur.status = status;
        if (bookmarked != null) cur.bookmarked = bookmarked;
        if (personalNote != null) cur.personalNote = personalNote;
        if (lastScore != null) cur.lastScore = lastScore;
        if (incrementPractice) cur.timesPracticed++;

        String sql = """
                INSERT INTO user_question_progress
                (user_id, question_id, status, is_bookmarked, personal_note, times_practiced, last_score)
                VALUES (?, ?, ?, ?, ?, ?, ?)
                ON DUPLICATE KEY UPDATE
                    status = VALUES(status),
                    is_bookmarked = VALUES(is_bookmarked),
                    personal_note = VALUES(personal_note),
                    times_practiced = VALUES(times_practiced),
                    last_score = VALUES(last_score)
                """;
        try (Connection conn = openConnection(); PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setLong(1, cur.userId);
            ps.setLong(2, cur.questionId);
            ps.setString(3, cur.status);
            ps.setBoolean(4, cur.bookmarked);
            ps.setString(5, cur.personalNote);
            ps.setInt(6, cur.timesPracticed);
            if (cur.lastScore == null) ps.setNull(7, Types.INTEGER);
            else ps.setInt(7, cur.lastScore);
            ps.executeUpdate();
            cur.updatedAt = Instant.now().toString();
            return cur;
        } catch (SQLException e) {
            throw new RuntimeException("Failed saving question progress", e);
        }
    }

    @Override
    public MockInterviewSession createMockSession(MockInterviewSession session) {
        String sql = """
                INSERT INTO mock_interviews
                (user_id, category, difficulty, question_count, time_limit_sec, status, question_ids_json)
                VALUES (?, ?, ?, ?, ?, ?, ?)
                """;
        try (Connection conn = openConnection();
             PreparedStatement ps = conn.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {
            ps.setLong(1, session.userId);
            ps.setString(2, session.category);
            ps.setString(3, session.difficulty);
            ps.setInt(4, session.questionCount);
            ps.setInt(5, session.timeLimitSec);
            ps.setString(6, session.status);
            ps.setString(7, JsonUtil.stringify(session.questionIds));
            ps.executeUpdate();
            try (ResultSet keys = ps.getGeneratedKeys()) {
                if (keys.next()) {
                    session.id = keys.getLong(1);
                    session.startedAt = Instant.now().toString();
                    return session;
                }
            }
            throw new RuntimeException("No generated key for mock session");
        } catch (SQLException e) {
            throw new RuntimeException("Failed creating mock session", e);
        }
    }

    @Override
    public Optional<MockInterviewSession> findMockSession(long sessionId, long userId) {
        String sql = "SELECT * FROM mock_interviews WHERE id = ? AND user_id = ? LIMIT 1";
        try (Connection conn = openConnection(); PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setLong(1, sessionId);
            ps.setLong(2, userId);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() ? Optional.of(mapSession(rs)) : Optional.empty();
            }
        } catch (SQLException e) {
            throw new RuntimeException("Failed loading mock session", e);
        }
    }

    @Override
    public List<MockInterviewSession> listMockSessionsForUser(long userId) {
        List<MockInterviewSession> list = new ArrayList<>();
        String sql = "SELECT * FROM mock_interviews WHERE user_id = ? ORDER BY id DESC";
        try (Connection conn = openConnection(); PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setLong(1, userId);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    list.add(mapSession(rs));
                }
            }
        } catch (SQLException e) {
            throw new RuntimeException("Failed listing mock sessions", e);
        }
        return list;
    }

    @Override
    public MockInterviewAnswer saveMockAnswer(MockInterviewAnswer answer) {
        String sql = """
                INSERT INTO mock_interview_answers
                (session_id, question_id, position_index, user_answer, score, concept_score, structure_score,
                 matched_points_json, missed_points_json, feedback, time_spent_sec, skipped)
                VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)
                ON DUPLICATE KEY UPDATE
                    user_answer = VALUES(user_answer),
                    score = VALUES(score),
                    concept_score = VALUES(concept_score),
                    structure_score = VALUES(structure_score),
                    matched_points_json = VALUES(matched_points_json),
                    missed_points_json = VALUES(missed_points_json),
                    feedback = VALUES(feedback),
                    time_spent_sec = VALUES(time_spent_sec),
                    skipped = VALUES(skipped),
                    answered_at = UTC_TIMESTAMP()
                """;
        try (Connection conn = openConnection(); PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setLong(1, answer.sessionId);
            ps.setLong(2, answer.questionId);
            ps.setInt(3, answer.positionIndex);
            ps.setString(4, answer.userAnswer);
            ps.setInt(5, answer.score);
            ps.setInt(6, answer.conceptScore);
            ps.setInt(7, answer.structureScore);
            ps.setString(8, JsonUtil.stringify(answer.matchedPoints));
            ps.setString(9, JsonUtil.stringify(answer.missedPoints));
            ps.setString(10, answer.feedback);
            ps.setInt(11, answer.timeSpentSec);
            ps.setBoolean(12, answer.skipped);
            ps.executeUpdate();
            answer.answeredAt = Instant.now().toString();
            return answer;
        } catch (SQLException e) {
            throw new RuntimeException("Failed saving mock answer", e);
        }
    }

    @Override
    public List<MockInterviewAnswer> listMockAnswers(long sessionId) {
        List<MockInterviewAnswer> list = new ArrayList<>();
        String sql = "SELECT * FROM mock_interview_answers WHERE session_id = ? ORDER BY position_index ASC";
        try (Connection conn = openConnection(); PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setLong(1, sessionId);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    MockInterviewAnswer a = new MockInterviewAnswer();
                    a.id = rs.getLong("id");
                    a.sessionId = rs.getLong("session_id");
                    a.questionId = rs.getLong("question_id");
                    a.positionIndex = rs.getInt("position_index");
                    a.userAnswer = rs.getString("user_answer");
                    a.score = rs.getInt("score");
                    a.conceptScore = rs.getInt("concept_score");
                    a.structureScore = rs.getInt("structure_score");
                    a.matchedPoints = JsonUtil.parseStringList(rs.getString("matched_points_json"));
                    a.missedPoints = JsonUtil.parseStringList(rs.getString("missed_points_json"));
                    a.feedback = rs.getString("feedback");
                    a.timeSpentSec = rs.getInt("time_spent_sec");
                    a.skipped = rs.getBoolean("skipped");
                    a.answeredAt = toIso(rs.getTimestamp("answered_at"));
                    list.add(a);
                }
            }
        } catch (SQLException e) {
            throw new RuntimeException("Failed listing mock answers", e);
        }
        return list;
    }

    @Override
    public MockInterviewSession completeMockSession(MockInterviewSession session) {
        String sql = """
                UPDATE mock_interviews
                SET overall_score = ?, grade = ?, summary_feedback = ?, total_duration_sec = ?,
                    status = 'completed', completed_at = UTC_TIMESTAMP()
                WHERE id = ? AND user_id = ?
                """;
        try (Connection conn = openConnection(); PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setInt(1, session.overallScore);
            ps.setString(2, session.grade);
            ps.setString(3, session.summaryFeedback);
            ps.setInt(4, session.totalDurationSec);
            ps.setLong(5, session.id);
            ps.setLong(6, session.userId);
            ps.executeUpdate();
            session.status = "completed";
            session.completedAt = Instant.now().toString();
            return session;
        } catch (SQLException e) {
            throw new RuntimeException("Failed completing mock session", e);
        }
    }

    @Override
    public void deleteMockSession(long sessionId, long userId) {
        try (Connection conn = openConnection();
             PreparedStatement ps = conn.prepareStatement("DELETE FROM mock_interviews WHERE id = ? AND user_id = ?")) {
            ps.setLong(1, sessionId);
            ps.setLong(2, userId);
            ps.executeUpdate();
        } catch (SQLException ignored) {}
    }

    @Override
    public void logActivity(long userId, String activityDate, String activityType, Integer score, String detail) {
        String sql = "INSERT INTO activity_log (user_id, activity_date, activity_type, score, detail) VALUES (?, ?, ?, ?, ?)";
        try (Connection conn = openConnection(); PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setLong(1, userId);
            ps.setDate(2, java.sql.Date.valueOf(LocalDate.parse(activityDate)));
            ps.setString(3, activityType);
            if (score == null) ps.setNull(4, Types.INTEGER);
            else ps.setInt(4, score);
            ps.setString(5, detail);
            ps.executeUpdate();
        } catch (SQLException ignored) {}
    }

    @Override
    public List<ActivityEntry> listActivityForUser(long userId, int limit) {
        List<ActivityEntry> list = new ArrayList<>();
        String sql = "SELECT * FROM activity_log WHERE user_id = ? ORDER BY id DESC LIMIT ?";
        try (Connection conn = openConnection(); PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setLong(1, userId);
            ps.setInt(2, limit);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    ActivityEntry e = new ActivityEntry();
                    e.id = rs.getLong("id");
                    e.userId = rs.getLong("user_id");
                    e.activityDate = rs.getDate("activity_date").toString();
                    e.activityType = rs.getString("activity_type");
                    int sc = rs.getInt("score");
                    e.score = rs.wasNull() ? null : sc;
                    e.detail = rs.getString("detail");
                    e.createdAt = toIso(rs.getTimestamp("created_at"));
                    list.add(e);
                }
            }
        } catch (SQLException e) {
            throw new RuntimeException("Failed listing activity", e);
        }
        return list;
    }

    // ==================== Mappers ====================

    private static User mapUser(ResultSet rs) throws SQLException {
        User u = new User();
        u.id = rs.getLong("id");
        u.fullName = rs.getString("full_name");
        u.email = rs.getString("email");
        u.passwordHash = rs.getString("password_hash");
        u.passwordSalt = rs.getString("password_salt");
        u.targetRole = rs.getString("target_role");
        u.experienceLevel = rs.getString("experience_level");
        u.dailyGoal = rs.getInt("daily_goal");
        u.createdAt = toIso(rs.getTimestamp("created_at"));
        u.lastLoginAt = toIso(rs.getTimestamp("last_login_at"));
        return u;
    }

    private static Question mapQuestion(ResultSet rs) throws SQLException {
        Question q = new Question();
        q.id = rs.getLong("id");
        q.slug = rs.getString("slug");
        q.title = rs.getString("title");
        q.category = rs.getString("category");
        q.difficulty = rs.getString("difficulty");
        q.prompt = rs.getString("prompt");
        q.idealAnswer = rs.getString("ideal_answer");
        q.codeSnippet = rs.getString("code_snippet");
        q.codeLanguage = rs.getString("code_language");
        q.keyPoints = JsonUtil.parseStringList(rs.getString("key_points_json"));
        q.followUp = rs.getString("follow_up");
        q.tags = JsonUtil.parseStringList(rs.getString("tags_json"));
        q.estimatedMinutes = rs.getInt("estimated_minutes");
        return q;
    }

    private static MockInterviewSession mapSession(ResultSet rs) throws SQLException {
        MockInterviewSession s = new MockInterviewSession();
        s.id = rs.getLong("id");
        s.userId = rs.getLong("user_id");
        s.category = rs.getString("category");
        s.difficulty = rs.getString("difficulty");
        s.questionCount = rs.getInt("question_count");
        s.timeLimitSec = rs.getInt("time_limit_sec");
        s.totalDurationSec = rs.getInt("total_duration_sec");
        s.overallScore = rs.getInt("overall_score");
        s.grade = rs.getString("grade");
        s.summaryFeedback = rs.getString("summary_feedback");
        s.status = rs.getString("status");
        s.startedAt = toIso(rs.getTimestamp("started_at"));
        s.completedAt = toIso(rs.getTimestamp("completed_at"));
        String qidsJson = rs.getString("question_ids_json");
        if (qidsJson != null && !qidsJson.isBlank()) {
            Object parsed = JsonUtil.parse(qidsJson);
            if (parsed instanceof List<?> list) {
                for (Object item : list) {
                    if (item instanceof Number n) s.questionIds.add(n.longValue());
                }
            }
        }
        return s;
    }

    private static String toIso(Timestamp ts) {
        if (ts == null) return null;
        LocalDateTime ldt = ts.toLocalDateTime();
        return ldt.toInstant(ZoneOffset.UTC).toString();
    }
}
