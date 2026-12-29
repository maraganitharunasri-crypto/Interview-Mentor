package com.interviewmentor.db;

import com.interviewmentor.model.*;
import com.interviewmentor.service.QuestionBankSeed;
import com.interviewmentor.util.JsonUtil;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.time.Instant;
import java.util.*;

/**
 * Zero-dependency persistent JSON file repository.
 * Activates when db.mode=local or as a seamless fallback in db.mode=auto
 * when MySQL JDBC driver / MySQL server is unavailable.
 */
public class LocalFileRepository implements AppRepository {

    private final Path storePath;
    private final String fallbackReason;

    private long nextUserId = 1;
    private long nextQuestionId = 1;
    private long nextSessionId = 1;
    private long nextAnswerId = 1;
    private long nextActivityId = 1;

    private final Map<Long, User> users = new LinkedHashMap<>();
    private final Map<String, SessionRecord> sessions = new LinkedHashMap<>();
    private final Map<Long, Question> questions = new LinkedHashMap<>();
    private final Map<String, UserQuestionProgress> progressMap = new LinkedHashMap<>();
    private final Map<Long, MockInterviewSession> mockSessions = new LinkedHashMap<>();
    private final Map<Long, List<MockInterviewAnswer>> mockAnswers = new LinkedHashMap<>();
    private final List<ActivityEntry> activityLog = new ArrayList<>();

    private record SessionRecord(String token, long userId, String expiresAt) {}

    public LocalFileRepository(Path storePath, String fallbackReason) {
        this.storePath = storePath;
        this.fallbackReason = fallbackReason;
    }

    @Override
    public String backendMode() {
        return "local";
    }

    @Override
    public String backendDescription() {
        if (fallbackReason == null || fallbackReason.isBlank()) {
            return "Local persistent JSON store (" + storePath + ")";
        }
        return "Local persistent JSON store (" + fallbackReason + ")";
    }

    @Override
    public boolean isHealthy() {
        return true;
    }

    @Override
    public synchronized void initialize() {
        if (Files.exists(storePath)) {
            loadFromDisk();
        }
        if (questions.isEmpty()) {
            for (Question q : QuestionBankSeed.buildQuestions()) {
                q.id = nextQuestionId++;
                questions.put(q.id, q);
            }
            saveToDisk();
        }
    }

    @Override
    public synchronized Optional<User> findUserByEmail(String email) {
        if (email == null) return Optional.empty();
        String norm = email.trim().toLowerCase(Locale.ROOT);
        return users.values().stream()
                .filter(u -> u.email != null && u.email.toLowerCase(Locale.ROOT).equals(norm))
                .findFirst()
                .map(LocalFileRepository::copyUser);
    }

    @Override
    public synchronized Optional<User> findUserById(long userId) {
        User u = users.get(userId);
        return u == null ? Optional.empty() : Optional.of(copyUser(u));
    }

    @Override
    public synchronized User createUser(User user) {
        User stored = copyUser(user);
        stored.id = nextUserId++;
        stored.email = stored.email.trim().toLowerCase(Locale.ROOT);
        if (stored.createdAt == null) stored.createdAt = nowIso();
        users.put(stored.id, stored);
        saveToDisk();
        return copyUser(stored);
    }

    @Override
    public synchronized User updateUserProfile(long userId, String fullName, String targetRole, String experienceLevel, int dailyGoal) {
        User u = users.get(userId);
        if (u == null) throw new NoSuchElementException("User not found");
        u.fullName = fullName;
        u.targetRole = targetRole;
        u.experienceLevel = experienceLevel;
        u.dailyGoal = dailyGoal;
        saveToDisk();
        return copyUser(u);
    }

    @Override
    public synchronized void updateLastLogin(long userId) {
        User u = users.get(userId);
        if (u != null) {
            u.lastLoginAt = nowIso();
            saveToDisk();
        }
    }

    @Override
    public synchronized void createSession(String token, long userId, String expiresAtIso) {
        // Prune expired sessions occasionally
        String now = nowIso();
        sessions.values().removeIf(s -> s.expiresAt.compareTo(now) < 0);
        sessions.put(token, new SessionRecord(token, userId, expiresAtIso));
        saveToDisk();
    }

    @Override
    public synchronized Optional<User> findUserBySessionToken(String token) {
        if (token == null || token.isBlank()) return Optional.empty();
        SessionRecord rec = sessions.get(token);
        if (rec == null) return Optional.empty();
        if (rec.expiresAt.compareTo(nowIso()) < 0) {
            sessions.remove(token);
            saveToDisk();
            return Optional.empty();
        }
        return findUserById(rec.userId);
    }

    @Override
    public synchronized void deleteSession(String token) {
        if (token != null && sessions.remove(token) != null) {
            saveToDisk();
        }
    }

    @Override
    public synchronized List<Question> listAllQuestions() {
        List<Question> list = new ArrayList<>();
        for (Question q : questions.values()) {
            list.add(copyQuestion(q));
        }
        return list;
    }

    @Override
    public synchronized Optional<Question> findQuestionById(long questionId) {
        Question q = questions.get(questionId);
        return q == null ? Optional.empty() : Optional.of(copyQuestion(q));
    }

    @Override
    public synchronized long countQuestions() {
        return questions.size();
    }

    @Override
    public synchronized Map<Long, UserQuestionProgress> getProgressMapForUser(long userId) {
        Map<Long, UserQuestionProgress> result = new LinkedHashMap<>();
        String prefix = userId + ":";
        for (Map.Entry<String, UserQuestionProgress> entry : progressMap.entrySet()) {
            if (entry.getKey().startsWith(prefix)) {
                result.put(entry.getValue().questionId, copyProgress(entry.getValue()));
            }
        }
        return result;
    }

    @Override
    public synchronized UserQuestionProgress upsertQuestionProgress(
            long userId, long questionId, String status, Boolean bookmarked,
            String personalNote, Integer lastScore, boolean incrementPractice
    ) {
        String key = userId + ":" + questionId;
        UserQuestionProgress p = progressMap.computeIfAbsent(key, k -> {
            UserQuestionProgress np = new UserQuestionProgress();
            np.userId = userId;
            np.questionId = questionId;
            return np;
        });
        if (status != null) p.status = status;
        if (bookmarked != null) p.bookmarked = bookmarked;
        if (personalNote != null) p.personalNote = personalNote;
        if (lastScore != null) p.lastScore = lastScore;
        if (incrementPractice) p.timesPracticed++;
        p.updatedAt = nowIso();
        saveToDisk();
        return copyProgress(p);
    }

    @Override
    public synchronized MockInterviewSession createMockSession(MockInterviewSession session) {
        MockInterviewSession stored = copySession(session);
        stored.id = nextSessionId++;
        if (stored.startedAt == null) stored.startedAt = nowIso();
        mockSessions.put(stored.id, stored);
        mockAnswers.put(stored.id, new ArrayList<>());
        saveToDisk();
        return copySession(stored);
    }

    @Override
    public synchronized Optional<MockInterviewSession> findMockSession(long sessionId, long userId) {
        MockInterviewSession s = mockSessions.get(sessionId);
        if (s == null || s.userId != userId) return Optional.empty();
        return Optional.of(copySession(s));
    }

    @Override
    public synchronized List<MockInterviewSession> listMockSessionsForUser(long userId) {
        List<MockInterviewSession> list = new ArrayList<>();
        for (MockInterviewSession s : mockSessions.values()) {
            if (s.userId == userId) {
                list.add(copySession(s));
            }
        }
        list.sort((a, b) -> Long.compare(b.id, a.id));
        return list;
    }

    @Override
    public synchronized MockInterviewAnswer saveMockAnswer(MockInterviewAnswer answer) {
        List<MockInterviewAnswer> list = mockAnswers.computeIfAbsent(answer.sessionId, k -> new ArrayList<>());
        MockInterviewAnswer existing = list.stream()
                .filter(a -> a.questionId == answer.questionId)
                .findFirst().orElse(null);
        MockInterviewAnswer stored = copyAnswer(answer);
        if (existing != null) {
            stored.id = existing.id;
            list.remove(existing);
        } else {
            stored.id = nextAnswerId++;
        }
        if (stored.answeredAt == null) stored.answeredAt = nowIso();
        list.add(stored);
        list.sort(Comparator.comparingInt(a -> a.positionIndex));
        saveToDisk();
        return copyAnswer(stored);
    }

    @Override
    public synchronized List<MockInterviewAnswer> listMockAnswers(long sessionId) {
        List<MockInterviewAnswer> list = mockAnswers.getOrDefault(sessionId, List.of());
        List<MockInterviewAnswer> copy = new ArrayList<>();
        for (MockInterviewAnswer a : list) {
            copy.add(copyAnswer(a));
        }
        return copy;
    }

    @Override
    public synchronized MockInterviewSession completeMockSession(MockInterviewSession session) {
        MockInterviewSession existing = mockSessions.get(session.id);
        if (existing == null) throw new NoSuchElementException("Mock session not found");
        existing.overallScore = session.overallScore;
        existing.grade = session.grade;
        existing.summaryFeedback = session.summaryFeedback;
        existing.totalDurationSec = session.totalDurationSec;
        existing.status = "completed";
        if (session.completedAt != null) existing.completedAt = session.completedAt;
        else existing.completedAt = nowIso();
        saveToDisk();
        return copySession(existing);
    }

    @Override
    public synchronized void deleteMockSession(long sessionId, long userId) {
        MockInterviewSession existing = mockSessions.get(sessionId);
        if (existing != null && existing.userId == userId) {
            mockSessions.remove(sessionId);
            mockAnswers.remove(sessionId);
            saveToDisk();
        }
    }

    @Override
    public synchronized void logActivity(long userId, String activityDate, String activityType, Integer score, String detail) {
        ActivityEntry e = new ActivityEntry();
        e.id = nextActivityId++;
        e.userId = userId;
        e.activityDate = activityDate;
        e.activityType = activityType;
        e.score = score;
        e.detail = detail;
        e.createdAt = nowIso();
        activityLog.add(e);
        saveToDisk();
    }

    @Override
    public synchronized List<ActivityEntry> listActivityForUser(long userId, int limit) {
        List<ActivityEntry> list = new ArrayList<>();
        for (int i = activityLog.size() - 1; i >= 0 && list.size() < limit; i--) {
            ActivityEntry e = activityLog.get(i);
            if (e.userId == userId) {
                ActivityEntry c = new ActivityEntry();
                c.id = e.id;
                c.userId = e.userId;
                c.activityDate = e.activityDate;
                c.activityType = e.activityType;
                c.score = e.score;
                c.detail = e.detail;
                c.createdAt = e.createdAt;
                list.add(c);
            }
        }
        return list;
    }

    // ==================== Disk Persistence ====================

    private void saveToDisk() {
        try {
            if (storePath.getParent() != null) {
                Files.createDirectories(storePath.getParent());
            }
            Map<String, Object> root = new LinkedHashMap<>();
            Map<String, Object> seq = new LinkedHashMap<>();
            seq.put("user", nextUserId);
            seq.put("question", nextQuestionId);
            seq.put("session", nextSessionId);
            seq.put("answer", nextAnswerId);
            seq.put("activity", nextActivityId);
            root.put("sequences", seq);

            List<Map<String, Object>> userList = new ArrayList<>();
            for (User u : users.values()) {
                Map<String, Object> m = u.toPublicMap();
                m.put("passwordHash", u.passwordHash);
                m.put("passwordSalt", u.passwordSalt);
                userList.add(m);
            }
            root.put("users", userList);

            List<Map<String, Object>> sessionList = new ArrayList<>();
            for (SessionRecord sr : sessions.values()) {
                Map<String, Object> m = new LinkedHashMap<>();
                m.put("token", sr.token);
                m.put("userId", sr.userId);
                m.put("expiresAt", sr.expiresAt);
                sessionList.add(m);
            }
            root.put("sessions", sessionList);

            List<Map<String, Object>> qList = new ArrayList<>();
            for (Question q : questions.values()) {
                Map<String, Object> m = new LinkedHashMap<>();
                m.put("id", q.id);
                m.put("slug", q.slug);
                m.put("title", q.title);
                m.put("category", q.category);
                m.put("difficulty", q.difficulty);
                m.put("prompt", q.prompt);
                m.put("idealAnswer", q.idealAnswer);
                m.put("codeSnippet", q.codeSnippet);
                m.put("codeLanguage", q.codeLanguage);
                m.put("keyPoints", q.keyPoints);
                m.put("followUp", q.followUp);
                m.put("tags", q.tags);
                m.put("estimatedMinutes", q.estimatedMinutes);
                qList.add(m);
            }
            root.put("questions", qList);

            List<Map<String, Object>> pList = new ArrayList<>();
            for (UserQuestionProgress p : progressMap.values()) {
                Map<String, Object> m = new LinkedHashMap<>();
                m.put("userId", p.userId);
                m.put("questionId", p.questionId);
                m.put("status", p.status);
                m.put("bookmarked", p.bookmarked);
                m.put("personalNote", p.personalNote);
                m.put("timesPracticed", p.timesPracticed);
                m.put("lastScore", p.lastScore);
                m.put("updatedAt", p.updatedAt);
                pList.add(m);
            }
            root.put("progress", pList);

            List<Map<String, Object>> msList = new ArrayList<>();
            for (MockInterviewSession ms : mockSessions.values()) {
                Map<String, Object> m = ms.toSummaryMap();
                m.put("userId", ms.userId);
                msList.add(m);
            }
            root.put("mockSessions", msList);

            List<Map<String, Object>> maList = new ArrayList<>();
            for (List<MockInterviewAnswer> answers : mockAnswers.values()) {
                for (MockInterviewAnswer a : answers) {
                    maList.add(a.toMap(null));
                }
            }
            root.put("mockAnswers", maList);

            List<Map<String, Object>> actList = new ArrayList<>();
            for (ActivityEntry e : activityLog) {
                Map<String, Object> m = e.toMap();
                m.put("userId", e.userId);
                actList.add(m);
            }
            root.put("activityLog", actList);

            Path tmp = storePath.resolveSibling(storePath.getFileName() + ".tmp");
            Files.writeString(tmp, JsonUtil.stringify(root), StandardCharsets.UTF_8);
            try {
                Files.move(tmp, storePath, StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE);
            } catch (AtomicMoveNotSupportedException e) {
                Files.move(tmp, storePath, StandardCopyOption.REPLACE_EXISTING);
            }
        } catch (IOException e) {
            System.err.println("[LocalStore] Failed saving store: " + e.getMessage());
        }
    }

    @SuppressWarnings("unchecked")
    private void loadFromDisk() {
        try {
            String raw = Files.readString(storePath, StandardCharsets.UTF_8);
            Map<String, Object> root = JsonUtil.parseObject(raw);

            Object seqObj = root.get("sequences");
            if (seqObj instanceof Map<?, ?> seq) {
                Map<String, Object> s = (Map<String, Object>) seq;
                nextUserId = JsonUtil.getLong(s, "user", 1);
                nextQuestionId = JsonUtil.getLong(s, "question", 1);
                nextSessionId = JsonUtil.getLong(s, "session", 1);
                nextAnswerId = JsonUtil.getLong(s, "answer", 1);
                nextActivityId = JsonUtil.getLong(s, "activity", 1);
            }

            for (Map<String, Object> m : listOfMaps(root.get("users"))) {
                User u = new User();
                u.id = JsonUtil.getLong(m, "id", 0);
                u.fullName = JsonUtil.getString(m, "fullName", "");
                u.email = JsonUtil.getString(m, "email", "");
                u.passwordHash = JsonUtil.getString(m, "passwordHash", "");
                u.passwordSalt = JsonUtil.getString(m, "passwordSalt", "");
                u.targetRole = JsonUtil.getString(m, "targetRole", "Software Engineer");
                u.experienceLevel = JsonUtil.getString(m, "experienceLevel", "Junior");
                u.dailyGoal = JsonUtil.getInt(m, "dailyGoal", 3);
                u.createdAt = JsonUtil.getString(m, "createdAt", nowIso());
                u.lastLoginAt = m.get("lastLoginAt") == null ? null : String.valueOf(m.get("lastLoginAt"));
                users.put(u.id, u);
            }

            for (Map<String, Object> m : listOfMaps(root.get("sessions"))) {
                String tok = JsonUtil.getString(m, "token", "");
                long uid = JsonUtil.getLong(m, "userId", 0);
                String exp = JsonUtil.getString(m, "expiresAt", "");
                if (!tok.isBlank() && uid > 0) {
                    sessions.put(tok, new SessionRecord(tok, uid, exp));
                }
            }

            for (Map<String, Object> m : listOfMaps(root.get("questions"))) {
                Question q = new Question();
                q.id = JsonUtil.getLong(m, "id", 0);
                q.slug = JsonUtil.getString(m, "slug", "");
                q.title = JsonUtil.getString(m, "title", "");
                q.category = JsonUtil.getString(m, "category", "");
                q.difficulty = JsonUtil.getString(m, "difficulty", "Medium");
                q.prompt = JsonUtil.getString(m, "prompt", "");
                q.idealAnswer = JsonUtil.getString(m, "idealAnswer", "");
                q.codeSnippet = JsonUtil.getString(m, "codeSnippet", "");
                q.codeLanguage = JsonUtil.getString(m, "codeLanguage", "");
                q.keyPoints = toStringList(m.get("keyPoints"));
                q.followUp = JsonUtil.getString(m, "followUp", "");
                q.tags = toStringList(m.get("tags"));
                q.estimatedMinutes = JsonUtil.getInt(m, "estimatedMinutes", 5);
                questions.put(q.id, q);
            }

            for (Map<String, Object> m : listOfMaps(root.get("progress"))) {
                UserQuestionProgress p = new UserQuestionProgress();
                p.userId = JsonUtil.getLong(m, "userId", 0);
                p.questionId = JsonUtil.getLong(m, "questionId", 0);
                p.status = JsonUtil.getString(m, "status", "unseen");
                p.bookmarked = JsonUtil.getBoolean(m, "bookmarked", false);
                p.personalNote = JsonUtil.getString(m, "personalNote", "");
                p.timesPracticed = JsonUtil.getInt(m, "timesPracticed", 0);
                p.lastScore = m.get("lastScore") instanceof Number n ? n.intValue() : null;
                p.updatedAt = JsonUtil.getString(m, "updatedAt", nowIso());
                progressMap.put(p.userId + ":" + p.questionId, p);
            }

            for (Map<String, Object> m : listOfMaps(root.get("mockSessions"))) {
                MockInterviewSession ms = new MockInterviewSession();
                ms.id = JsonUtil.getLong(m, "id", 0);
                ms.userId = JsonUtil.getLong(m, "userId", 0);
                ms.category = JsonUtil.getString(m, "category", "All");
                ms.difficulty = JsonUtil.getString(m, "difficulty", "Mixed");
                ms.questionCount = JsonUtil.getInt(m, "questionCount", 0);
                ms.timeLimitSec = JsonUtil.getInt(m, "timeLimitSec", 0);
                ms.totalDurationSec = JsonUtil.getInt(m, "totalDurationSec", 0);
                ms.overallScore = JsonUtil.getInt(m, "overallScore", 0);
                ms.grade = JsonUtil.getString(m, "grade", "In Progress");
                ms.summaryFeedback = JsonUtil.getString(m, "summaryFeedback", "");
                ms.status = JsonUtil.getString(m, "status", "in_progress");
                ms.startedAt = JsonUtil.getString(m, "startedAt", nowIso());
                ms.completedAt = m.get("completedAt") == null ? null : String.valueOf(m.get("completedAt"));
                ms.questionIds = toLongList(m.get("questionIds"));
                mockSessions.put(ms.id, ms);
                mockAnswers.put(ms.id, new ArrayList<>());
            }

            for (Map<String, Object> m : listOfMaps(root.get("mockAnswers"))) {
                MockInterviewAnswer a = new MockInterviewAnswer();
                a.id = JsonUtil.getLong(m, "id", 0);
                a.sessionId = JsonUtil.getLong(m, "sessionId", 0);
                a.questionId = JsonUtil.getLong(m, "questionId", 0);
                a.positionIndex = JsonUtil.getInt(m, "positionIndex", 0);
                a.userAnswer = JsonUtil.getString(m, "userAnswer", "");
                a.score = JsonUtil.getInt(m, "score", 0);
                a.conceptScore = JsonUtil.getInt(m, "conceptScore", 0);
                a.structureScore = JsonUtil.getInt(m, "structureScore", 0);
                a.matchedPoints = toStringList(m.get("matchedPoints"));
                a.missedPoints = toStringList(m.get("missedPoints"));
                a.feedback = JsonUtil.getString(m, "feedback", "");
                a.timeSpentSec = JsonUtil.getInt(m, "timeSpentSec", 0);
                a.skipped = JsonUtil.getBoolean(m, "skipped", false);
                a.answeredAt = JsonUtil.getString(m, "answeredAt", nowIso());
                mockAnswers.computeIfAbsent(a.sessionId, k -> new ArrayList<>()).add(a);
            }
            for (List<MockInterviewAnswer> l : mockAnswers.values()) {
                l.sort(Comparator.comparingInt(a -> a.positionIndex));
            }

            for (Map<String, Object> m : listOfMaps(root.get("activityLog"))) {
                ActivityEntry e = new ActivityEntry();
                e.id = JsonUtil.getLong(m, "id", 0);
                e.userId = JsonUtil.getLong(m, "userId", 0);
                e.activityDate = JsonUtil.getString(m, "activityDate", "");
                e.activityType = JsonUtil.getString(m, "activityType", "");
                e.score = m.get("score") instanceof Number n ? n.intValue() : null;
                e.detail = JsonUtil.getString(m, "detail", "");
                e.createdAt = JsonUtil.getString(m, "createdAt", nowIso());
                activityLog.add(e);
            }
        } catch (Exception e) {
            System.err.println("[LocalStore] Starting fresh after read error: " + e.getMessage());
        }
    }

    @SuppressWarnings("unchecked")
    private static List<Map<String, Object>> listOfMaps(Object obj) {
        List<Map<String, Object>> result = new ArrayList<>();
        if (obj instanceof List<?> list) {
            for (Object item : list) {
                if (item instanceof Map<?, ?> m) {
                    result.add((Map<String, Object>) m);
                }
            }
        }
        return result;
    }

    private static List<String> toStringList(Object obj) {
        List<String> list = new ArrayList<>();
        if (obj instanceof List<?> raw) {
            for (Object item : raw) {
                if (item != null) list.add(String.valueOf(item));
            }
        }
        return list;
    }

    private static List<Long> toLongList(Object obj) {
        List<Long> list = new ArrayList<>();
        if (obj instanceof List<?> raw) {
            for (Object item : raw) {
                if (item instanceof Number n) list.add(n.longValue());
            }
        }
        return list;
    }

    private static String nowIso() {
        return Instant.now().toString();
    }

    private static User copyUser(User u) {
        User c = new User();
        c.id = u.id;
        c.fullName = u.fullName;
        c.email = u.email;
        c.passwordHash = u.passwordHash;
        c.passwordSalt = u.passwordSalt;
        c.targetRole = u.targetRole;
        c.experienceLevel = u.experienceLevel;
        c.dailyGoal = u.dailyGoal;
        c.createdAt = u.createdAt;
        c.lastLoginAt = u.lastLoginAt;
        return c;
    }

    private static Question copyQuestion(Question q) {
        Question c = new Question();
        c.id = q.id;
        c.slug = q.slug;
        c.title = q.title;
        c.category = q.category;
        c.difficulty = q.difficulty;
        c.prompt = q.prompt;
        c.idealAnswer = q.idealAnswer;
        c.codeSnippet = q.codeSnippet;
        c.codeLanguage = q.codeLanguage;
        c.keyPoints = new ArrayList<>(q.keyPoints);
        c.followUp = q.followUp;
        c.tags = new ArrayList<>(q.tags);
        c.estimatedMinutes = q.estimatedMinutes;
        return c;
    }

    private static UserQuestionProgress copyProgress(UserQuestionProgress p) {
        UserQuestionProgress c = new UserQuestionProgress();
        c.userId = p.userId;
        c.questionId = p.questionId;
        c.status = p.status;
        c.bookmarked = p.bookmarked;
        c.personalNote = p.personalNote;
        c.timesPracticed = p.timesPracticed;
        c.lastScore = p.lastScore;
        c.updatedAt = p.updatedAt;
        return c;
    }

    private static MockInterviewSession copySession(MockInterviewSession s) {
        MockInterviewSession c = new MockInterviewSession();
        c.id = s.id;
        c.userId = s.userId;
        c.category = s.category;
        c.difficulty = s.difficulty;
        c.questionCount = s.questionCount;
        c.timeLimitSec = s.timeLimitSec;
        c.totalDurationSec = s.totalDurationSec;
        c.overallScore = s.overallScore;
        c.grade = s.grade;
        c.summaryFeedback = s.summaryFeedback;
        c.status = s.status;
        c.startedAt = s.startedAt;
        c.completedAt = s.completedAt;
        c.questionIds = new ArrayList<>(s.questionIds);
        return c;
    }

    private static MockInterviewAnswer copyAnswer(MockInterviewAnswer a) {
        MockInterviewAnswer c = new MockInterviewAnswer();
        c.id = a.id;
        c.sessionId = a.sessionId;
        c.questionId = a.questionId;
        c.positionIndex = a.positionIndex;
        c.userAnswer = a.userAnswer;
        c.score = a.score;
        c.conceptScore = a.conceptScore;
        c.structureScore = a.structureScore;
        c.matchedPoints = new ArrayList<>(a.matchedPoints);
        c.missedPoints = new ArrayList<>(a.missedPoints);
        c.feedback = a.feedback;
        c.timeSpentSec = a.timeSpentSec;
        c.skipped = a.skipped;
        c.answeredAt = a.answeredAt;
        return c;
    }
}
