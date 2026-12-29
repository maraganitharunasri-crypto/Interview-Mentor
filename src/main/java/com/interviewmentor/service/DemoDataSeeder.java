package com.interviewmentor.service;

import com.interviewmentor.db.AppRepository;
import com.interviewmentor.model.*;
import com.interviewmentor.util.PasswordUtil;

import java.time.LocalDate;
import java.util.List;

/**
 * Seeds a demo student account (alex@interviewmentor.dev / Password123!)
 * with realistic sample progress so evaluators can explore analytics immediately.
 * Newly registered students start with a clean slate.
 */
public final class DemoDataSeeder {

    public static final String DEMO_EMAIL = "alex@interviewmentor.dev";
    public static final String DEMO_PASSWORD = "Password123!";

    private DemoDataSeeder() {}

    public static void ensureDemoUser(AppRepository repo) {
        if (repo.findUserByEmail(DEMO_EMAIL).isPresent()) {
            return;
        }

        PasswordUtil.PasswordHash hash = PasswordUtil.hashPassword(DEMO_PASSWORD);
        User demo = new User();
        demo.fullName = "Alex Sharma";
        demo.email = DEMO_EMAIL;
        demo.passwordHash = hash.hash();
        demo.passwordSalt = hash.salt();
        demo.targetRole = "Backend Java Engineer";
        demo.experienceLevel = "Mid-Level";
        demo.dailyGoal = 4;
        User saved = repo.createUser(demo);

        List<Question> all = repo.listAllQuestions();
        if (all.size() < 20) return;

        // Seed curated question progress across topics
        int[] masteredIdx = {0, 1, 3, 8, 9, 12, 16, 18, 19, 24, 28, 32, 34, 40, 43};
        int[] reviewIdx = {2, 4, 10, 11, 22, 26, 39, 47};
        int[] bookmarkedIdx = {4, 9, 11, 22, 26, 31, 39, 44};

        for (int idx : masteredIdx) {
            if (idx < all.size()) {
                repo.upsertQuestionProgress(saved.id, all.get(idx).id, "mastered", null,
                        "Key takeaway: practice stating complexity and trade-offs first.", 82 + (idx % 14), true);
            }
        }
        for (int idx : reviewIdx) {
            if (idx < all.size()) {
                repo.upsertQuestionProgress(saved.id, all.get(idx).id, "review", null,
                        "Revisit edge cases before next mock session.", 56 + (idx % 15), true);
            }
        }
        for (int idx : bookmarkedIdx) {
            if (idx < all.size()) {
                repo.upsertQuestionProgress(saved.id, all.get(idx).id, null, true, null, null, false);
            }
        }

        // Seed 3 historical completed mock interviews for score trend chart
        seedMockSession(repo, saved.id, "Java & OOP", "Mixed", List.of(all.get(8), all.get(9), all.get(12)),
                List.of(
                        "Encapsulation hides private fields behind public methods. Abstraction exposes essential behavior using interfaces. Inheritance is an is-a relationship and polymorphism supports overloading and overriding via dynamic dispatch. Prefer composition over inheritance to avoid tight coupling.",
                        "HashMap stores entries in a bucket array with default load factor 0.75. Collisions chain as a linked list and treeify into a red-black tree after threshold 8 when capacity >= 64. Resizing doubles capacity. Equal objects must share identical hashCode so prefer immutable keys.",
                        "== compares primitive values or object references, while equals() compares logical values. Strings are immutable for thread safety and hash caching and live in the string constant pool. Using new String creates a separate heap object."
                ), 720, LocalDate.now().minusDays(6));

        seedMockSession(repo, saved.id, "SQL & Databases", "Medium", List.of(all.get(16), all.get(17), all.get(20)),
                List.of(
                        "ACID stands for atomicity all or nothing, consistency constraints, isolation concurrency, and durability via redo logs. Read Committed avoids dirty reads. Repeatable Read uses MVCC in InnoDB to prevent non-repeatable reads, and Serializable prevents phantom reads.",
                        "B+ tree indexes keep sorted keys with linked leaf nodes for fast range scans. Clustered index stores row data while secondary indexes point to the primary key. Composite indexes follow leftmost prefix rule, and indexes add write overhead on insert and update.",
                        "WHERE filters rows before grouping and cannot use aggregates, while HAVING filters groups after aggregation. Execution order goes FROM, WHERE, GROUP BY, HAVING, SELECT, ORDER BY, LIMIT."
                ), 640, LocalDate.now().minusDays(3));

        seedMockSession(repo, saved.id, "All", "Mixed", List.of(all.get(0), all.get(25), all.get(32), all.get(40)),
                List.of(
                        "Brute force takes O(n^2) time. Sorting with two pointers takes O(n log n). Optimal hash map lookup stores seen elements and checks complement target minus x in O(n) time and O(n) space, handling duplicates cleanly.",
                        "Cache-aside uses lazy loading from DB on miss. Write-through writes synchronously to cache and DB, while write-behind flushes async. Prevent cache stampede with single-flight locks, cache penetration with bloom filters, and cache avalanche with jittered TTLs.",
                        "Idempotency means repeated requests produce the same state. PUT replaces full resources and PATCH does partial updates. POST is not idempotent without an idempotency key. 401 is unauthenticated and 403 is forbidden.",
                        "A process has an isolated address space whereas threads share heap and code with private stacks and registers. Process context switching flushes TLB and switches page tables, making threads lighter. Threads communicate via shared memory and need synchronization."
                ), 980, LocalDate.now().minusDays(1));

        // Seed 6-day streak activity entries
        for (int d = 5; d >= 0; d--) {
            LocalDate date = LocalDate.now().minusDays(d);
            repo.logActivity(saved.id, date.toString(), "question_mastered", 80 + (d * 2), "Practiced core concept question");
            if (d % 2 == 0) {
                repo.logActivity(saved.id, date.toString(), "question_review", 68, "Marked follow-up question for review");
            }
        }
    }

    private static void seedMockSession(
            AppRepository repo, long userId, String category, String difficulty,
            List<Question> qs, List<String> answers, int durationSec, LocalDate date
    ) {
        MockInterviewSession s = new MockInterviewSession();
        s.userId = userId;
        s.category = category;
        s.difficulty = difficulty;
        s.questionCount = qs.size();
        s.timeLimitSec = 180;
        s.status = "in_progress";
        s.questionIds = qs.stream().map(q -> q.id).toList();
        MockInterviewSession created = repo.createMockSession(s);

        int total = 0;
        for (int i = 0; i < qs.size(); i++) {
            Question q = qs.get(i);
            String ans = answers.get(i);
            AnswerEvaluator.Evaluation eval = AnswerEvaluator.evaluate(q, ans, false);
            MockInterviewAnswer ma = new MockInterviewAnswer();
            ma.sessionId = created.id;
            ma.questionId = q.id;
            ma.positionIndex = i;
            ma.userAnswer = ans;
            ma.score = eval.score();
            ma.conceptScore = eval.conceptScore();
            ma.structureScore = eval.structureScore();
            ma.matchedPoints = eval.matchedPoints();
            ma.missedPoints = eval.missedPoints();
            ma.feedback = eval.feedback();
            ma.timeSpentSec = durationSec / qs.size();
            ma.skipped = false;
            repo.saveMockAnswer(ma);
            total += eval.score();
        }
        int avg = Math.round((float) total / qs.size());
        created.overallScore = avg;
        created.grade = AnswerEvaluator.gradeForScore(avg);
        created.totalDurationSec = durationSec;
        created.summaryFeedback = AnswerEvaluator.sessionSummary(avg, qs.size(), 0, category);
        created.completedAt = date.atTime(18, 30).toInstant(java.time.ZoneOffset.UTC).toString();
        repo.completeMockSession(created);
        repo.logActivity(userId, date.toString(), "mock_completed", avg, category + " mock (" + qs.size() + " questions)");
    }
}
