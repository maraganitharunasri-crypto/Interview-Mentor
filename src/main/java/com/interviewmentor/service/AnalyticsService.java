package com.interviewmentor.service;

import com.interviewmentor.db.AppRepository;
import com.interviewmentor.model.*;

import java.time.LocalDate;
import java.util.*;

/**
 * Computes dashboard KPIs, readiness score, streak, category mastery,
 * difficulty breakdown, weekly activity charts, and score trends.
 */
public final class AnalyticsService {

    private AnalyticsService() {}

    public static Map<String, Object> buildDashboardData(AppRepository repo, User user) {
        List<Question> questions = repo.listAllQuestions();
        Map<Long, UserQuestionProgress> progressMap = repo.getProgressMapForUser(user.id);
        List<MockInterviewSession> sessions = repo.listMockSessionsForUser(user.id);
        List<MockInterviewSession> completed = sessions.stream()
                .filter(s -> "completed".equals(s.status))
                .toList();
        List<ActivityEntry> activities = repo.listActivityForUser(user.id, 300);

        int totalQuestions = questions.size();
        int mastered = 0;
        int review = 0;
        int bookmarked = 0;
        int practiced = 0;

        Map<String, int[]> catStats = new LinkedHashMap<>(); // [total, mastered, review, scoreSum, scoreCount]
        for (String cat : QuestionBankSeed.CATEGORIES) {
            catStats.put(cat, new int[5]);
        }

        for (Question q : questions) {
            int[] cs = catStats.computeIfAbsent(q.category, k -> new int[5]);
            cs[0]++;
            UserQuestionProgress p = progressMap.get(q.id);
            if (p != null) {
                if ("mastered".equals(p.status)) { mastered++; cs[1]++; }
                else if ("review".equals(p.status)) { review++; cs[2]++; }
                if (p.bookmarked) bookmarked++;
                if (p.timesPracticed > 0 || !"unseen".equals(p.status)) practiced++;
                if (p.lastScore != null) { cs[3] += p.lastScore; cs[4]++; }
            }
        }

        int avgMockScore = completed.isEmpty() ? 0 :
                (int) Math.round(completed.stream().mapToInt(s -> s.overallScore).average().orElse(0));
        int totalMockSeconds = completed.stream().mapToInt(s -> s.totalDurationSec).sum();
        int bestMockScore = completed.stream().mapToInt(s -> s.overallScore).max().orElse(0);

        int streak = computeStreak(activities);
        int todayCount = countActivitiesOn(activities, LocalDate.now().toString());
        int readiness = computeReadinessScore(totalQuestions, mastered, review, completed.size(), avgMockScore, streak);

        List<Map<String, Object>> categoryMastery = new ArrayList<>();
        String weakestCategory = null;
        int lowestPct = 101;
        for (Map.Entry<String, int[]> entry : catStats.entrySet()) {
            int[] s = entry.getValue();
            int pct = s[0] == 0 ? 0 : (int) Math.round(((s[1] + s[2] * 0.35) / s[0]) * 100.0);
            int avgCatScore = s[4] == 0 ? 0 : Math.round((float) s[3] / s[4]);
            Map<String, Object> m = new LinkedHashMap<>();
            m.put("category", entry.getKey());
            m.put("total", s[0]);
            m.put("mastered", s[1]);
            m.put("review", s[2]);
            m.put("masteryPercent", Math.min(100, pct));
            m.put("avgScore", avgCatScore);
            categoryMastery.add(m);
            if (pct < lowestPct) {
                lowestPct = pct;
                weakestCategory = entry.getKey();
            }
        }

        // 7-day weekly activity bar series
        List<Map<String, Object>> weeklyActivity = new ArrayList<>();
        LocalDate today = LocalDate.now();
        for (int i = 6; i >= 0; i--) {
            LocalDate d = today.minusDays(i);
            String ds = d.toString();
            int count = countActivitiesOn(activities, ds);
            Map<String, Object> day = new LinkedHashMap<>();
            day.put("date", ds);
            day.put("label", d.getDayOfWeek().name().substring(0, 3));
            day.put("count", count);
            weeklyActivity.add(day);
        }

        // Recommended next questions: prioritize "review", then unseen in weakest category
        List<Map<String, Object>> recommended = new ArrayList<>();
        List<Question> reviewList = new ArrayList<>();
        List<Question> weakUnseen = new ArrayList<>();
        List<Question> otherUnseen = new ArrayList<>();
        for (Question q : questions) {
            UserQuestionProgress p = progressMap.get(q.id);
            String st = p == null ? "unseen" : p.status;
            if ("review".equals(st)) reviewList.add(q);
            else if ("unseen".equals(st)) {
                if (q.category.equals(weakestCategory)) weakUnseen.add(q);
                else otherUnseen.add(q);
            }
        }
        for (Question q : combine(reviewList, weakUnseen, otherUnseen, 4)) {
            recommended.add(q.toMap(progressMap.get(q.id)));
        }

        List<Map<String, Object>> recentMocks = completed.stream()
                .limit(5)
                .map(MockInterviewSession::toSummaryMap)
                .toList();

        Map<String, Object> out = new LinkedHashMap<>();
        out.put("totalQuestions", totalQuestions);
        out.put("masteredCount", mastered);
        out.put("reviewCount", review);
        out.put("bookmarkedCount", bookmarked);
        out.put("practicedCount", practiced);
        out.put("completedMocks", completed.size());
        out.put("avgMockScore", avgMockScore);
        out.put("bestMockScore", bestMockScore);
        out.put("totalStudyMinutes", Math.max(practiced * 5, totalMockSeconds / 60));
        out.put("streakDays", streak);
        out.put("todayCompleted", todayCount);
        out.put("dailyGoal", user.dailyGoal);
        out.put("readinessScore", readiness);
        out.put("weakestCategory", weakestCategory == null ? "System Design" : weakestCategory);
        out.put("categoryMastery", categoryMastery);
        out.put("weeklyActivity", weeklyActivity);
        out.put("recommendedQuestions", recommended);
        out.put("recentMocks", recentMocks);
        return out;
    }

    public static Map<String, Object> buildProgressAnalytics(AppRepository repo, User user) {
        Map<String, Object> base = buildDashboardData(repo, user);
        List<Question> questions = repo.listAllQuestions();
        Map<Long, UserQuestionProgress> progressMap = repo.getProgressMapForUser(user.id);
        List<MockInterviewSession> completed = repo.listMockSessionsForUser(user.id).stream()
                .filter(s -> "completed".equals(s.status))
                .toList();
        List<ActivityEntry> activities = repo.listActivityForUser(user.id, 300);

        // Difficulty breakdown
        Map<String, int[]> diffMap = new LinkedHashMap<>();
        diffMap.put("Easy", new int[3]);   // [total, mastered, review]
        diffMap.put("Medium", new int[3]);
        diffMap.put("Hard", new int[3]);
        for (Question q : questions) {
            int[] d = diffMap.computeIfAbsent(q.difficulty, k -> new int[3]);
            d[0]++;
            UserQuestionProgress p = progressMap.get(q.id);
            if (p != null) {
                if ("mastered".equals(p.status)) d[1]++;
                else if ("review".equals(p.status)) d[2]++;
            }
        }
        List<Map<String, Object>> difficultyBreakdown = new ArrayList<>();
        for (Map.Entry<String, int[]> e : diffMap.entrySet()) {
            int[] d = e.getValue();
            Map<String, Object> m = new LinkedHashMap<>();
            m.put("difficulty", e.getKey());
            m.put("total", d[0]);
            m.put("mastered", d[1]);
            m.put("review", d[2]);
            m.put("percent", d[0] == 0 ? 0 : Math.round((float) d[1] / d[0] * 100));
            difficultyBreakdown.add(m);
        }

        // Mock score trend (oldest -> newest)
        List<MockInterviewSession> chronological = new ArrayList<>(completed);
        Collections.reverse(chronological);
        List<Map<String, Object>> scoreTrend = new ArrayList<>();
        for (int i = 0; i < chronological.size(); i++) {
            MockInterviewSession s = chronological.get(i);
            Map<String, Object> pt = new LinkedHashMap<>();
            pt.put("sessionId", s.id);
            pt.put("label", "Mock #" + (i + 1));
            pt.put("category", s.category);
            pt.put("score", s.overallScore);
            pt.put("grade", s.grade);
            pt.put("date", s.completedAt == null ? s.startedAt : s.completedAt);
            scoreTrend.add(pt);
        }

        // 14-day heatmap
        List<Map<String, Object>> heatmap = new ArrayList<>();
        LocalDate today = LocalDate.now();
        for (int i = 13; i >= 0; i--) {
            LocalDate d = today.minusDays(i);
            String ds = d.toString();
            Map<String, Object> cell = new LinkedHashMap<>();
            cell.put("date", ds);
            cell.put("dayLabel", d.getMonthValue() + "/" + d.getDayOfMonth());
            cell.put("count", countActivitiesOn(activities, ds));
            heatmap.add(cell);
        }

        base.put("difficultyBreakdown", difficultyBreakdown);
        base.put("scoreTrend", scoreTrend);
        base.put("heatmap", heatmap);
        base.put("allMocks", completed.stream().map(MockInterviewSession::toSummaryMap).toList());
        base.put("recentActivity", activities.stream().limit(25).map(ActivityEntry::toMap).toList());
        return base;
    }

    public static String buildCsvReport(AppRepository repo, User user) {
        List<Question> questions = repo.listAllQuestions();
        Map<Long, UserQuestionProgress> progressMap = repo.getProgressMapForUser(user.id);
        List<MockInterviewSession> mocks = repo.listMockSessionsForUser(user.id);

        StringBuilder sb = new StringBuilder();
        sb.append("Interview Mentor Progress Report\n");
        sb.append("Student,").append(csv(user.fullName)).append("\n");
        sb.append("Email,").append(csv(user.email)).append("\n");
        sb.append("Target Role,").append(csv(user.targetRole)).append("\n");
        sb.append("Generated,").append(LocalDate.now()).append("\n\n");

        sb.append("QUESTION PROGRESS\n");
        sb.append("ID,Category,Difficulty,Title,Status,Bookmarked,Times Practiced,Last Score,Note\n");
        for (Question q : questions) {
            UserQuestionProgress p = progressMap.get(q.id);
            sb.append(q.id).append(',')
              .append(csv(q.category)).append(',')
              .append(csv(q.difficulty)).append(',')
              .append(csv(q.title)).append(',')
              .append(csv(p == null ? "unseen" : p.status)).append(',')
              .append(p != null && p.bookmarked ? "Yes" : "No").append(',')
              .append(p == null ? 0 : p.timesPracticed).append(',')
              .append(p == null || p.lastScore == null ? "" : p.lastScore).append(',')
              .append(csv(p == null || p.personalNote == null ? "" : p.personalNote))
              .append('\n');
        }

        sb.append("\nMOCK INTERVIEW HISTORY\n");
        sb.append("Session ID,Date,Category,Difficulty,Questions,Duration (sec),Score,Grade,Status\n");
        for (MockInterviewSession s : mocks) {
            sb.append(s.id).append(',')
              .append(csv(s.completedAt != null ? s.completedAt : s.startedAt)).append(',')
              .append(csv(s.category)).append(',')
              .append(csv(s.difficulty)).append(',')
              .append(s.questionCount).append(',')
              .append(s.totalDurationSec).append(',')
              .append(s.overallScore).append(',')
              .append(csv(s.grade)).append(',')
              .append(csv(s.status))
              .append('\n');
        }
        return sb.toString();
    }

    private static int computeReadinessScore(int totalQ, int mastered, int review, int completedMocks, int avgMock, int streak) {
        if (totalQ == 0) return 0;
        double coverage = Math.min(1.0, (mastered + review * 0.35) / Math.max(1, totalQ * 0.75)) * 45.0;
        double mockPerf = completedMocks == 0 ? 0 : (avgMock / 100.0) * 35.0;
        double volumeBonus = Math.min(10.0, completedMocks * 2.5);
        double consistency = Math.min(10.0, streak * 2.0);
        return (int) Math.min(100, Math.round(coverage + mockPerf + volumeBonus + consistency));
    }

    private static int computeStreak(List<ActivityEntry> activities) {
        Set<String> dates = new HashSet<>();
        for (ActivityEntry e : activities) {
            if (e.activityDate != null && !e.activityDate.isBlank()) {
                dates.add(e.activityDate);
            }
        }
        if (dates.isEmpty()) return 0;
        LocalDate cursor = LocalDate.now();
        if (!dates.contains(cursor.toString())) {
            cursor = cursor.minusDays(1);
            if (!dates.contains(cursor.toString())) return 0;
        }
        int streak = 0;
        while (dates.contains(cursor.toString())) {
            streak++;
            cursor = cursor.minusDays(1);
        }
        return streak;
    }

    private static int countActivitiesOn(List<ActivityEntry> activities, String dateStr) {
        int count = 0;
        for (ActivityEntry e : activities) {
            if (dateStr.equals(e.activityDate)) count++;
        }
        return count;
    }

    private static List<Question> combine(List<Question> a, List<Question> b, List<Question> c, int limit) {
        List<Question> out = new ArrayList<>();
        for (Question q : a) { if (out.size() < limit) out.add(q); }
        for (Question q : b) { if (out.size() < limit) out.add(q); }
        for (Question q : c) { if (out.size() < limit) out.add(q); }
        return out;
    }

    private static String csv(String s) {
        if (s == null) return "\"\"";
        return "\"" + s.replace("\"", "\"\"").replace("\n", " ").replace("\r", " ") + "\"";
    }
}
