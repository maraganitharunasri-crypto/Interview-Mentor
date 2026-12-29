package com.interviewmentor.server;

import com.interviewmentor.db.AppRepository;
import com.interviewmentor.model.*;
import com.interviewmentor.service.AnalyticsService;
import com.interviewmentor.service.AnswerEvaluator;
import com.interviewmentor.service.QuestionBankSeed;
import com.interviewmentor.util.JsonUtil;
import com.interviewmentor.util.PasswordUtil;
import com.sun.net.httpserver.Headers;
import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;

import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.InetSocketAddress;
import java.net.URLDecoder;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Instant;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.*;
import java.util.concurrent.Executors;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Pure Java HTTP server exposing REST APIs and serving the static web frontend.
 */
public class ApiServer {

    private static final String SESSION_COOKIE = "im_session";
    private static final Pattern QUESTION_PROGRESS_PATH = Pattern.compile("^/api/questions/(\\d+)/progress$");
    private static final Pattern MOCK_DETAIL_PATH = Pattern.compile("^/api/mock-interviews/(\\d+)$");
    private static final Pattern MOCK_ANSWER_PATH = Pattern.compile("^/api/mock-interviews/(\\d+)/answers$");
    private static final Pattern MOCK_COMPLETE_PATH = Pattern.compile("^/api/mock-interviews/(\\d+)/complete$");
    private static final Pattern EMAIL_PATTERN = Pattern.compile("^[^\\s@]+@[^\\s@]+\\.[^\\s@]+$");

    private final AppRepository repo;
    private final String host;
    private final int port;
    private final Path staticRoot;
    private HttpServer server;

    public ApiServer(AppRepository repo, String host, int port, Path staticRoot) {
        this.repo = repo;
        this.host = host;
        this.port = port;
        this.staticRoot = staticRoot.toAbsolutePath().normalize();
    }

    public void start() throws IOException {
        server = HttpServer.create(new InetSocketAddress(host, port), 0);
        server.createContext("/", this::handleRequest);
        server.setExecutor(Executors.newVirtualThreadPerTaskExecutor());
        server.start();
    }

    public void stop() {
        if (server != null) {
            server.stop(0);
        }
    }

    private void handleRequest(HttpExchange ex) throws IOException {
        try {
            String path = ex.getRequestURI().getPath();
            String method = ex.getRequestMethod().toUpperCase(Locale.ROOT);

            if ("OPTIONS".equals(method)) {
                addSecurityHeaders(ex.getResponseHeaders());
                ex.getResponseHeaders().set("Access-Control-Allow-Methods", "GET, POST, PUT, DELETE, OPTIONS");
                ex.getResponseHeaders().set("Access-Control-Allow-Headers", "Content-Type, Authorization");
                ex.sendResponseHeaders(204, -1);
                return;
            }

            if (path.startsWith("/api/")) {
                handleApi(ex, path, method);
            } else {
                handleStatic(ex, path);
            }
        } catch (IllegalArgumentException e) {
            sendJson(ex, 400, errorMap(e.getMessage()));
        } catch (NoSuchElementException e) {
            sendJson(ex, 404, errorMap(e.getMessage()));
        } catch (Exception e) {
            System.err.println("[API Error] " + ex.getRequestMethod() + " " + ex.getRequestURI() + " -> " + e.getMessage());
            e.printStackTrace();
            sendJson(ex, 500, errorMap("Internal server error. Please try again."));
        }
    }

    private void handleApi(HttpExchange ex, String path, String method) throws IOException {
        // Public endpoints
        if ("/api/health".equals(path) && "GET".equals(method)) {
            Map<String, Object> m = new LinkedHashMap<>();
            m.put("status", "ok");
            m.put("databaseMode", repo.backendMode());
            m.put("databaseDescription", repo.backendDescription());
            m.put("databaseHealthy", repo.isHealthy());
            m.put("questionCount", repo.countQuestions());
            m.put("categories", QuestionBankSeed.CATEGORIES);
            sendJson(ex, 200, m);
            return;
        }
        if ("/api/auth/register".equals(path) && "POST".equals(method)) {
            handleRegister(ex);
            return;
        }
        if ("/api/auth/login".equals(path) && "POST".equals(method)) {
            handleLogin(ex);
            return;
        }
        if ("/api/auth/logout".equals(path) && "POST".equals(method)) {
            handleLogout(ex);
            return;
        }

        // Protected endpoints
        Optional<User> authUser = resolveAuthenticatedUser(ex);
        if (authUser.isEmpty()) {
            sendJson(ex, 401, errorMap("Authentication required. Please sign in."));
            return;
        }
        User user = authUser.get();

        if ("/api/auth/me".equals(path) && "GET".equals(method)) {
            Map<String, Object> m = new LinkedHashMap<>();
            m.put("user", user.toPublicMap());
            m.put("databaseMode", repo.backendMode());
            m.put("databaseDescription", repo.backendDescription());
            sendJson(ex, 200, m);
            return;
        }
        if ("/api/auth/profile".equals(path) && "PUT".equals(method)) {
            handleUpdateProfile(ex, user);
            return;
        }
        if ("/api/dashboard".equals(path) && "GET".equals(method)) {
            sendJson(ex, 200, AnalyticsService.buildDashboardData(repo, user));
            return;
        }
        if ("/api/progress".equals(path) && "GET".equals(method)) {
            sendJson(ex, 200, AnalyticsService.buildProgressAnalytics(repo, user));
            return;
        }
        if ("/api/progress/export".equals(path) && "GET".equals(method)) {
            String csv = AnalyticsService.buildCsvReport(repo, user);
            byte[] bytes = csv.getBytes(StandardCharsets.UTF_8);
            Headers h = ex.getResponseHeaders();
            addSecurityHeaders(h);
            h.set("Content-Type", "text/csv; charset=utf-8");
            h.set("Content-Disposition", "attachment; filename=\"interview-mentor-progress.csv\"");
            ex.sendResponseHeaders(200, bytes.length);
            try (OutputStream os = ex.getResponseBody()) { os.write(bytes); }
            return;
        }
        if ("/api/questions".equals(path) && "GET".equals(method)) {
            handleListQuestions(ex, user);
            return;
        }

        Matcher qProg = QUESTION_PROGRESS_PATH.matcher(path);
        if (qProg.matches() && "PUT".equals(method)) {
            long questionId = Long.parseLong(qProg.group(1));
            handleUpdateQuestionProgress(ex, user, questionId);
            return;
        }

        if ("/api/mock-interviews".equals(path) && "POST".equals(method)) {
            handleCreateMockInterview(ex, user);
            return;
        }
        if ("/api/mock-interviews".equals(path) && "GET".equals(method)) {
            List<Map<String, Object>> sessions = repo.listMockSessionsForUser(user.id).stream()
                    .map(MockInterviewSession::toSummaryMap)
                    .toList();
            sendJson(ex, 200, Map.of("sessions", sessions));
            return;
        }

        Matcher mockDetail = MOCK_DETAIL_PATH.matcher(path);
        if (mockDetail.matches()) {
            long sessionId = Long.parseLong(mockDetail.group(1));
            if ("GET".equals(method)) {
                handleGetMockInterview(ex, user, sessionId);
                return;
            }
            if ("DELETE".equals(method)) {
                repo.deleteMockSession(sessionId, user.id);
                sendJson(ex, 200, Map.of("deleted", true));
                return;
            }
        }

        Matcher mockAnswer = MOCK_ANSWER_PATH.matcher(path);
        if (mockAnswer.matches() && "POST".equals(method)) {
            handleSubmitMockAnswer(ex, user, Long.parseLong(mockAnswer.group(1)));
            return;
        }

        Matcher mockComplete = MOCK_COMPLETE_PATH.matcher(path);
        if (mockComplete.matches() && "POST".equals(method)) {
            handleCompleteMockInterview(ex, user, Long.parseLong(mockComplete.group(1)));
            return;
        }

        sendJson(ex, 404, errorMap("Endpoint not found: " + method + " " + path));
    }

    // ==================== Auth Handlers ====================

    private void handleRegister(HttpExchange ex) throws IOException {
        Map<String, Object> body = readJsonBody(ex);
        String fullName = JsonUtil.getString(body, "fullName", "").trim();
        String email = JsonUtil.getString(body, "email", "").trim().toLowerCase(Locale.ROOT);
        String password = JsonUtil.getString(body, "password", "");
        String targetRole = JsonUtil.getString(body, "targetRole", "Software Engineer").trim();
        String experienceLevel = JsonUtil.getString(body, "experienceLevel", "Junior").trim();

        if (fullName.length() < 2 || fullName.length() > 100) {
            throw new IllegalArgumentException("Full name must be between 2 and 100 characters.");
        }
        if (!EMAIL_PATTERN.matcher(email).matches()) {
            throw new IllegalArgumentException("Please enter a valid email address.");
        }
        if (password.length() < 8) {
            throw new IllegalArgumentException("Password must be at least 8 characters long.");
        }
        if (targetRole.isBlank()) targetRole = "Software Engineer";
        if (experienceLevel.isBlank()) experienceLevel = "Junior";

        if (repo.findUserByEmail(email).isPresent()) {
            sendJson(ex, 409, errorMap("An account with this email already exists."));
            return;
        }

        PasswordUtil.PasswordHash hash = PasswordUtil.hashPassword(password);
        User user = new User();
        user.fullName = fullName;
        user.email = email;
        user.passwordHash = hash.hash();
        user.passwordSalt = hash.salt();
        user.targetRole = targetRole.substring(0, Math.min(100, targetRole.length()));
        user.experienceLevel = experienceLevel.substring(0, Math.min(40, experienceLevel.length()));
        user.dailyGoal = 3;

        User created = repo.createUser(user);
        String token = createSessionAndSetCookie(ex, created.id);
        repo.updateLastLogin(created.id);

        Map<String, Object> res = new LinkedHashMap<>();
        res.put("user", created.toPublicMap());
        res.put("token", token);
        res.put("databaseMode", repo.backendMode());
        sendJson(ex, 201, res);
    }

    private void handleLogin(HttpExchange ex) throws IOException {
        Map<String, Object> body = readJsonBody(ex);
        String email = JsonUtil.getString(body, "email", "").trim().toLowerCase(Locale.ROOT);
        String password = JsonUtil.getString(body, "password", "");

        if (email.isBlank() || password.isBlank()) {
            throw new IllegalArgumentException("Email and password are required.");
        }

        Optional<User> opt = repo.findUserByEmail(email);
        if (opt.isEmpty() || !PasswordUtil.verifyPassword(password, opt.get().passwordHash, opt.get().passwordSalt)) {
            sendJson(ex, 401, errorMap("Invalid email or password."));
            return;
        }

        User user = opt.get();
        String token = createSessionAndSetCookie(ex, user.id);
        repo.updateLastLogin(user.id);

        Map<String, Object> res = new LinkedHashMap<>();
        res.put("user", user.toPublicMap());
        res.put("token", token);
        res.put("databaseMode", repo.backendMode());
        sendJson(ex, 200, res);
    }

    private void handleLogout(HttpExchange ex) throws IOException {
        String token = extractToken(ex);
        if (token != null) {
            repo.deleteSession(token);
        }
        ex.getResponseHeaders().add("Set-Cookie", SESSION_COOKIE + "=; Path=/; HttpOnly; SameSite=Lax; Max-Age=0");
        sendJson(ex, 200, Map.of("loggedOut", true));
    }

    private void handleUpdateProfile(HttpExchange ex, User user) throws IOException {
        Map<String, Object> body = readJsonBody(ex);
        String fullName = JsonUtil.getString(body, "fullName", user.fullName).trim();
        String targetRole = JsonUtil.getString(body, "targetRole", user.targetRole).trim();
        String experienceLevel = JsonUtil.getString(body, "experienceLevel", user.experienceLevel).trim();
        int dailyGoal = JsonUtil.getInt(body, "dailyGoal", user.dailyGoal);

        if (fullName.length() < 2) throw new IllegalArgumentException("Name must be at least 2 characters.");
        dailyGoal = Math.max(1, Math.min(20, dailyGoal));
        User updated = repo.updateUserProfile(user.id, fullName, targetRole, experienceLevel, dailyGoal);
        sendJson(ex, 200, Map.of("user", updated.toPublicMap()));
    }

    // ==================== Questions Handlers ====================

    private void handleListQuestions(HttpExchange ex, User user) throws IOException {
        Map<String, String> params = parseQuery(ex.getRequestURI().getRawQuery());
        String category = params.getOrDefault("category", "All");
        String difficulty = params.getOrDefault("difficulty", "All");
        String statusFilter = params.getOrDefault("status", "All");
        String bookmarkedOnly = params.getOrDefault("bookmarked", "false");
        String search = params.getOrDefault("search", "").trim().toLowerCase(Locale.ROOT);

        List<Question> all = repo.listAllQuestions();
        Map<Long, UserQuestionProgress> progressMap = repo.getProgressMapForUser(user.id);

        Map<String, Integer> categoryCounts = new LinkedHashMap<>();
        for (String cat : QuestionBankSeed.CATEGORIES) {
            categoryCounts.put(cat, 0);
        }
        for (Question q : all) {
            categoryCounts.put(q.category, categoryCounts.getOrDefault(q.category, 0) + 1);
        }

        List<Map<String, Object>> filtered = new ArrayList<>();
        for (Question q : all) {
            UserQuestionProgress p = progressMap.get(q.id);
            String st = p == null ? "unseen" : p.status;
            boolean bm = p != null && p.bookmarked;

            if (!"All".equalsIgnoreCase(category) && !category.isBlank() && !q.category.equalsIgnoreCase(category)) {
                continue;
            }
            if (!"All".equalsIgnoreCase(difficulty) && !difficulty.isBlank() && !q.difficulty.equalsIgnoreCase(difficulty)) {
                continue;
            }
            if ("bookmarked".equalsIgnoreCase(statusFilter) || "true".equalsIgnoreCase(bookmarkedOnly)) {
                if (!bm) continue;
            } else if (!"All".equalsIgnoreCase(statusFilter) && !statusFilter.isBlank() && !st.equalsIgnoreCase(statusFilter)) {
                continue;
            }
            if (!search.isBlank()) {
                boolean matches = q.title.toLowerCase(Locale.ROOT).contains(search)
                        || q.prompt.toLowerCase(Locale.ROOT).contains(search)
                        || q.category.toLowerCase(Locale.ROOT).contains(search)
                        || q.tags.stream().anyMatch(t -> t.toLowerCase(Locale.ROOT).contains(search));
                if (!matches) continue;
            }
            filtered.add(q.toMap(p));
        }

        Map<String, Object> res = new LinkedHashMap<>();
        res.put("questions", filtered);
        res.put("totalCount", all.size());
        res.put("categories", QuestionBankSeed.CATEGORIES);
        res.put("categoryCounts", categoryCounts);
        sendJson(ex, 200, res);
    }

    private void handleUpdateQuestionProgress(HttpExchange ex, User user, long questionId) throws IOException {
        Question q = repo.findQuestionById(questionId)
                .orElseThrow(() -> new NoSuchElementException("Question not found."));
        Map<String, Object> body = readJsonBody(ex);

        String status = null;
        if (body.containsKey("status")) {
            String candidate = JsonUtil.getString(body, "status", "unseen").toLowerCase(Locale.ROOT);
            if (!Set.of("unseen", "review", "mastered").contains(candidate)) {
                throw new IllegalArgumentException("Invalid status. Allowed: unseen, review, mastered.");
            }
            status = candidate;
        }
        Boolean bookmarked = body.containsKey("bookmarked") ? JsonUtil.getBoolean(body, "bookmarked", false) : null;
        String personalNote = null;
        if (body.containsKey("personalNote")) {
            String raw = JsonUtil.getString(body, "personalNote", "");
            personalNote = raw.length() > 4000 ? raw.substring(0, 4000) : raw;
        }

        boolean incPractice = "mastered".equals(status) || "review".equals(status);
        UserQuestionProgress updated = repo.upsertQuestionProgress(
                user.id, questionId, status, bookmarked, personalNote, null, incPractice
        );

        if ("mastered".equals(status)) {
            repo.logActivity(user.id, LocalDate.now().toString(), "question_mastered", 100, "Mastered: " + q.title);
        } else if ("review".equals(status)) {
            repo.logActivity(user.id, LocalDate.now().toString(), "question_review", null, "Flagged for review: " + q.title);
        } else if (personalNote != null && !personalNote.isBlank()) {
            repo.logActivity(user.id, LocalDate.now().toString(), "note_saved", null, "Updated notes: " + q.title);
        }

        sendJson(ex, 200, Map.of("question", q.toMap(updated)));
    }

    // ==================== Mock Interview Handlers ====================

    private void handleCreateMockInterview(HttpExchange ex, User user) throws IOException {
        Map<String, Object> body = readJsonBody(ex);
        String category = JsonUtil.getString(body, "category", "All").trim();
        String difficulty = JsonUtil.getString(body, "difficulty", "Mixed").trim();
        int count = Math.max(1, Math.min(10, JsonUtil.getInt(body, "count", 5)));
        int timeLimitSec = Math.max(0, Math.min(900, JsonUtil.getInt(body, "timeLimitSec", 180)));

        List<Question> pool = new ArrayList<>();
        for (Question q : repo.listAllQuestions()) {
            if (!"All".equalsIgnoreCase(category) && !category.isBlank() && !q.category.equalsIgnoreCase(category)) {
                continue;
            }
            if (!"Mixed".equalsIgnoreCase(difficulty) && !"All".equalsIgnoreCase(difficulty)
                    && !difficulty.isBlank() && !q.difficulty.equalsIgnoreCase(difficulty)) {
                continue;
            }
            pool.add(q);
        }
        if (pool.isEmpty()) {
            throw new IllegalArgumentException("No questions match the selected category and difficulty.");
        }

        Collections.shuffle(pool);
        int selectedCount = Math.min(count, pool.size());
        List<Question> selected = pool.subList(0, selectedCount);

        MockInterviewSession s = new MockInterviewSession();
        s.userId = user.id;
        s.category = category.isBlank() ? "All" : category;
        s.difficulty = difficulty.isBlank() ? "Mixed" : difficulty;
        s.questionCount = selectedCount;
        s.timeLimitSec = timeLimitSec;
        s.status = "in_progress";
        s.questionIds = selected.stream().map(q -> q.id).toList();

        MockInterviewSession created = repo.createMockSession(s);

        Map<String, Object> res = new LinkedHashMap<>();
        res.put("session", created.toSummaryMap());
        res.put("questions", selected.stream().map(Question::toPromptMap).toList());
        res.put("answers", List.of());
        sendJson(ex, 201, res);
    }

    private void handleGetMockInterview(HttpExchange ex, User user, long sessionId) throws IOException {
        MockInterviewSession session = repo.findMockSession(sessionId, user.id)
                .orElseThrow(() -> new NoSuchElementException("Mock interview session not found."));
        Map<Long, Question> questionMap = new LinkedHashMap<>();
        for (Question q : repo.listAllQuestions()) {
            questionMap.put(q.id, q);
        }

        List<MockInterviewAnswer> answers = repo.listMockAnswers(sessionId);
        List<Map<String, Object>> promptList = new ArrayList<>();
        for (Long qid : session.questionIds) {
            Question q = questionMap.get(qid);
            if (q != null) {
                promptList.add("completed".equals(session.status) ? q.toMap(null) : q.toPromptMap());
            }
        }
        List<Map<String, Object>> answerMaps = new ArrayList<>();
        for (MockInterviewAnswer a : answers) {
            answerMaps.add(a.toMap(questionMap.get(a.questionId)));
        }

        Map<String, Object> res = new LinkedHashMap<>();
        res.put("session", session.toSummaryMap());
        res.put("questions", promptList);
        res.put("answers", answerMaps);
        sendJson(ex, 200, res);
    }

    private void handleSubmitMockAnswer(HttpExchange ex, User user, long sessionId) throws IOException {
        MockInterviewSession session = repo.findMockSession(sessionId, user.id)
                .orElseThrow(() -> new NoSuchElementException("Mock interview session not found."));
        Map<String, Object> body = readJsonBody(ex);
        long questionId = JsonUtil.getLong(body, "questionId", 0);
        String userAnswer = JsonUtil.getString(body, "userAnswer", "");
        boolean skipped = JsonUtil.getBoolean(body, "skipped", false);
        int timeSpentSec = Math.max(0, Math.min(3600, JsonUtil.getInt(body, "timeSpentSec", 0)));

        int positionIndex = session.questionIds.indexOf(questionId);
        if (positionIndex < 0) {
            throw new IllegalArgumentException("Question does not belong to this mock session.");
        }
        Question question = repo.findQuestionById(questionId)
                .orElseThrow(() -> new NoSuchElementException("Question not found."));

        AnswerEvaluator.Evaluation eval = AnswerEvaluator.evaluate(question, userAnswer, skipped);

        MockInterviewAnswer ans = new MockInterviewAnswer();
        ans.sessionId = sessionId;
        ans.questionId = questionId;
        ans.positionIndex = positionIndex;
        ans.userAnswer = skipped ? "" : userAnswer.trim();
        ans.score = eval.score();
        ans.conceptScore = eval.conceptScore();
        ans.structureScore = eval.structureScore();
        ans.matchedPoints = eval.matchedPoints();
        ans.missedPoints = eval.missedPoints();
        ans.feedback = eval.feedback();
        ans.timeSpentSec = timeSpentSec;
        ans.skipped = skipped;

        MockInterviewAnswer saved = repo.saveMockAnswer(ans);

        // Update question mastery hint based on score
        String suggestedStatus = (!skipped && eval.score() >= 78) ? "mastered" : "review";
        repo.upsertQuestionProgress(user.id, questionId, suggestedStatus, null, null, eval.score(), true);

        sendJson(ex, 200, Map.of("evaluation", saved.toMap(question)));
    }

    private void handleCompleteMockInterview(HttpExchange ex, User user, long sessionId) throws IOException {
        MockInterviewSession session = repo.findMockSession(sessionId, user.id)
                .orElseThrow(() -> new NoSuchElementException("Mock interview session not found."));
        Map<String, Object> body = readJsonBody(ex);
        int reportedDuration = Math.max(0, JsonUtil.getInt(body, "totalDurationSec", 0));

        Map<Long, Question> questionMap = new LinkedHashMap<>();
        for (Question q : repo.listAllQuestions()) {
            questionMap.put(q.id, q);
        }

        List<MockInterviewAnswer> answers = repo.listMockAnswers(sessionId);
        Map<Long, MockInterviewAnswer> ansByQ = new HashMap<>();
        for (MockInterviewAnswer a : answers) ansByQ.put(a.questionId, a);

        // Auto-mark any unanswered questions as skipped
        for (int i = 0; i < session.questionIds.size(); i++) {
            long qid = session.questionIds.get(i);
            if (!ansByQ.containsKey(qid)) {
                Question q = questionMap.get(qid);
                if (q != null) {
                    AnswerEvaluator.Evaluation eval = AnswerEvaluator.evaluate(q, "", true);
                    MockInterviewAnswer sk = new MockInterviewAnswer();
                    sk.sessionId = sessionId;
                    sk.questionId = qid;
                    sk.positionIndex = i;
                    sk.userAnswer = "";
                    sk.score = 0;
                    sk.conceptScore = 0;
                    sk.structureScore = 0;
                    sk.matchedPoints = List.of();
                    sk.missedPoints = eval.missedPoints();
                    sk.feedback = eval.feedback();
                    sk.timeSpentSec = 0;
                    sk.skipped = true;
                    MockInterviewAnswer saved = repo.saveMockAnswer(sk);
                    ansByQ.put(qid, saved);
                }
            }
        }

        List<MockInterviewAnswer> finalAnswers = repo.listMockAnswers(sessionId);
        int sumScores = 0;
        int sumDuration = 0;
        int skippedCount = 0;
        int answeredCount = 0;
        Map<String, List<Integer>> catScores = new HashMap<>();

        for (MockInterviewAnswer a : finalAnswers) {
            sumScores += a.score;
            sumDuration += a.timeSpentSec;
            if (a.skipped) skippedCount++;
            else answeredCount++;
            Question q = questionMap.get(a.questionId);
            if (q != null) {
                catScores.computeIfAbsent(q.category, k -> new ArrayList<>()).add(a.score);
            }
        }

        String weakestCat = null;
        double lowestAvg = 101;
        for (Map.Entry<String, List<Integer>> e : catScores.entrySet()) {
            double avg = e.getValue().stream().mapToInt(Integer::intValue).average().orElse(0);
            if (avg < lowestAvg) {
                lowestAvg = avg;
                weakestCat = e.getKey();
            }
        }

        int overall = finalAnswers.isEmpty() ? 0 : Math.round((float) sumScores / finalAnswers.size());
        session.overallScore = overall;
        session.grade = AnswerEvaluator.gradeForScore(overall);
        session.totalDurationSec = Math.max(reportedDuration, sumDuration);
        session.summaryFeedback = AnswerEvaluator.sessionSummary(overall, answeredCount, skippedCount, weakestCat);

        MockInterviewSession completed = repo.completeMockSession(session);
        repo.logActivity(user.id, LocalDate.now().toString(), "mock_completed", overall,
                session.category + " mock (" + session.questionCount + " questions)");

        List<Map<String, Object>> answerMaps = new ArrayList<>();
        for (MockInterviewAnswer a : finalAnswers) {
            answerMaps.add(a.toMap(questionMap.get(a.questionId)));
        }

        Map<String, Object> res = new LinkedHashMap<>();
        res.put("session", completed.toSummaryMap());
        res.put("answers", answerMaps);
        sendJson(ex, 200, res);
    }

    // ==================== Static File Server ====================

    private void handleStatic(HttpExchange ex, String rawPath) throws IOException {
        String cleanPath = rawPath == null || rawPath.equals("/") ? "/index.html" : rawPath;
        if (cleanPath.contains("..")) {
            sendText(ex, 403, "Forbidden", "text/plain");
            return;
        }
        Path target = staticRoot.resolve(cleanPath.substring(1)).normalize();
        if (!target.startsWith(staticRoot) || Files.isDirectory(target)) {
            target = staticRoot.resolve("index.html");
        }
        if (!Files.exists(target)) {
            sendText(ex, 404, "Not Found", "text/plain");
            return;
        }
        byte[] bytes = Files.readAllBytes(target);
        Headers h = ex.getResponseHeaders();
        addSecurityHeaders(h);
        h.set("Content-Type", contentType(target.getFileName().toString()));
        h.set("Cache-Control", target.toString().endsWith(".html") ? "no-cache" : "public, max-age=300");
        ex.sendResponseHeaders(200, bytes.length);
        try (OutputStream os = ex.getResponseBody()) {
            os.write(bytes);
        }
    }

    // ==================== Helpers ====================

    private String createSessionAndSetCookie(HttpExchange ex, long userId) {
        String token = PasswordUtil.generateSessionToken();
        String expiresAt = Instant.now().plus(7, ChronoUnit.DAYS).toString();
        repo.createSession(token, userId, expiresAt);
        ex.getResponseHeaders().add("Set-Cookie",
                SESSION_COOKIE + "=" + token + "; Path=/; HttpOnly; SameSite=Lax; Max-Age=604800");
        return token;
    }

    private Optional<User> resolveAuthenticatedUser(HttpExchange ex) {
        String token = extractToken(ex);
        if (token == null || token.isBlank()) return Optional.empty();
        return repo.findUserBySessionToken(token);
    }

    private String extractToken(HttpExchange ex) {
        String auth = ex.getRequestHeaders().getFirst("Authorization");
        if (auth != null && auth.startsWith("Bearer ")) {
            return auth.substring(7).trim();
        }
        List<String> cookies = ex.getRequestHeaders().get("Cookie");
        if (cookies != null) {
            for (String header : cookies) {
                for (String part : header.split(";")) {
                    String[] kv = part.trim().split("=", 2);
                    if (kv.length == 2 && SESSION_COOKIE.equals(kv[0].trim())) {
                        return kv[1].trim();
                    }
                }
            }
        }
        return null;
    }

    private Map<String, Object> readJsonBody(HttpExchange ex) throws IOException {
        try (InputStream in = ex.getRequestBody()) {
            byte[] bytes = in.readNBytes(512 * 1024); // 512 KB cap
            String text = new String(bytes, StandardCharsets.UTF_8);
            return JsonUtil.parseObject(text);
        }
    }

    private void sendJson(HttpExchange ex, int status, Object payload) throws IOException {
        byte[] bytes = JsonUtil.stringify(payload).getBytes(StandardCharsets.UTF_8);
        Headers h = ex.getResponseHeaders();
        addSecurityHeaders(h);
        h.set("Content-Type", "application/json; charset=utf-8");
        h.set("Cache-Control", "no-store");
        ex.sendResponseHeaders(status, bytes.length);
        try (OutputStream os = ex.getResponseBody()) {
            os.write(bytes);
        }
    }

    private void sendText(HttpExchange ex, int status, String body, String contentType) throws IOException {
        byte[] bytes = body.getBytes(StandardCharsets.UTF_8);
        Headers h = ex.getResponseHeaders();
        addSecurityHeaders(h);
        h.set("Content-Type", contentType + "; charset=utf-8");
        ex.sendResponseHeaders(status, bytes.length);
        try (OutputStream os = ex.getResponseBody()) {
            os.write(bytes);
        }
    }

    private static void addSecurityHeaders(Headers h) {
        h.set("X-Content-Type-Options", "nosniff");
        h.set("X-Frame-Options", "DENY");
        h.set("Referrer-Policy", "same-origin");
    }

    private static Map<String, Object> errorMap(String message) {
        return Map.of("error", message == null ? "Unexpected error" : message);
    }

    private static Map<String, String> parseQuery(String rawQuery) {
        Map<String, String> map = new HashMap<>();
        if (rawQuery == null || rawQuery.isBlank()) return map;
        for (String pair : rawQuery.split("&")) {
            String[] kv = pair.split("=", 2);
            String key = URLDecoder.decode(kv[0], StandardCharsets.UTF_8);
            String val = kv.length == 2 ? URLDecoder.decode(kv[1], StandardCharsets.UTF_8) : "";
            map.put(key, val);
        }
        return map;
    }

    private static String contentType(String filename) {
        String lower = filename.toLowerCase(Locale.ROOT);
        if (lower.endsWith(".html")) return "text/html; charset=utf-8";
        if (lower.endsWith(".css")) return "text/css; charset=utf-8";
        if (lower.endsWith(".js")) return "application/javascript; charset=utf-8";
        if (lower.endsWith(".json")) return "application/json; charset=utf-8";
        if (lower.endsWith(".svg")) return "image/svg+xml";
        if (lower.endsWith(".png")) return "image/png";
        if (lower.endsWith(".jpg") || lower.endsWith(".jpeg")) return "image/jpeg";
        if (lower.endsWith(".ico")) return "image/x-icon";
        return "application/octet-stream";
    }
}
