package com.interviewmentor.service;

import com.interviewmentor.model.Question;

import java.util.*;
import java.util.regex.Pattern;

/**
 * Pure Java rubric evaluator for mock interview answers.
 * Scores answers out of 100 based on technical concept coverage, depth/structure,
 * and communication clarity, returning concrete strengths and missed key points.
 */
public final class AnswerEvaluator {

    private static final Pattern NON_ALNUM = Pattern.compile("[^a-z0-9+#]+");
    private static final Set<String> STOP_WORDS = Set.of(
            "the", "and", "for", "with", "that", "this", "from", "into", "over", "under",
            "are", "was", "were", "has", "have", "had", "not", "but", "can", "will", "would",
            "only", "also", "when", "then", "than", "each", "both", "more", "most", "very",
            "use", "used", "using", "via", "its", "their", "your", "you", "vs", "etc", "per"
    );

    private static final Set<String> REASONING_MARKERS = Set.of(
            "because", "therefore", "however", "although", "trade-off", "tradeoff",
            "whereas", "instead", "example", "complexity", "latency", "throughput",
            "memory", "space", "time", "scalable", "prevent", "avoid", "advantage", "drawback",
            "compare", "difference", "risk", "edge", "fallback", "guarantee"
    );

    private AnswerEvaluator() {}

    public record Evaluation(
            int score,
            int conceptScore,
            int structureScore,
            List<String> matchedPoints,
            List<String> missedPoints,
            String feedback
    ) {}

    public static Evaluation evaluate(Question question, String rawAnswer, boolean skipped) {
        if (skipped || rawAnswer == null || rawAnswer.isBlank()) {
            return new Evaluation(
                    0, 0, 0,
                    List.of(),
                    new ArrayList<>(question.keyPoints),
                    "Question skipped. Review the model answer and key takeaways below, then mark it for review to revisit later."
            );
        }

        String trimmed = rawAnswer.trim();
        String normalized = normalize(trimmed);
        Set<String> answerTokens = tokenize(normalized);
        String[] words = trimmed.split("\\s+");
        int wordCount = words.length;

        // 1. Concept coverage score (0 - 70)
        List<String> matched = new ArrayList<>();
        List<String> missed = new ArrayList<>();
        for (String keyPoint : question.keyPoints) {
            if (coversPoint(keyPoint, normalized, answerTokens)) {
                matched.add(keyPoint);
            } else {
                missed.add(keyPoint);
            }
        }
        int totalPoints = Math.max(1, question.keyPoints.size());
        double coverageRatio = (double) matched.size() / totalPoints;
        int conceptScore = (int) Math.round(coverageRatio * 70.0);

        // 2. Structure & depth score (0 - 30)
        int lengthScore;
        if (wordCount >= 75) lengthScore = 15;
        else if (wordCount >= 45) lengthScore = 12;
        else if (wordCount >= 25) lengthScore = 8;
        else if (wordCount >= 12) lengthScore = 4;
        else lengthScore = 1;

        int reasoningHits = 0;
        for (String marker : REASONING_MARKERS) {
            if (normalized.contains(marker)) {
                reasoningHits++;
            }
        }
        int reasoningScore = Math.min(10, reasoningHits * 2);

        // Big-O / code / structured punctuation bonus (up to 5)
        int clarityBonus = 0;
        if (trimmed.contains("O(") || trimmed.toLowerCase(Locale.ROOT).contains("o(1)")
                || trimmed.toLowerCase(Locale.ROOT).contains("o(n)") || trimmed.toLowerCase(Locale.ROOT).contains("o(log")) {
            clarityBonus += 2;
        }
        if (trimmed.contains("\n") || trimmed.contains("-") || trimmed.contains("1.") || trimmed.contains(":")) {
            clarityBonus += 2;
        }
        if (wordCount >= 20 && trimmed.contains(".")) {
            clarityBonus += 1;
        }
        int structureScore = Math.min(30, lengthScore + reasoningScore + clarityBonus);

        // Cap very short answers so keyword stuffing can't score 90
        int total = Math.min(100, conceptScore + structureScore);
        if (wordCount < 8) {
            total = Math.min(total, 30);
        } else if (wordCount < 15 && coverageRatio < 0.5) {
            total = Math.min(total, 45);
        }

        // Build concrete feedback
        StringBuilder fb = new StringBuilder();
        if (total >= 85) {
            fb.append("Strong, interview-ready response. You covered core concepts clearly and communicated trade-offs well.");
        } else if (total >= 70) {
            fb.append("Solid answer covering most essentials. Tightening a couple of missing nuances will elevate this to senior-level clarity.");
        } else if (total >= 50) {
            fb.append("Good foundation, though interviewers will probe deeper on the missed concepts below.");
        } else {
            fb.append("Partial attempt. Focus on building a structured explanation (definition -> mechanism -> complexity/trade-off -> example).");
        }

        if (!matched.isEmpty()) {
            fb.append(" Strengths: hit ").append(matched.size()).append("/").append(totalPoints)
              .append(" key points (").append(String.join(", ", matched.subList(0, Math.min(3, matched.size())))).append(").");
        }
        if (!missed.isEmpty()) {
            fb.append(" Next focus: explicitly mention ")
              .append(String.join(", ", missed.subList(0, Math.min(3, missed.size())))).append(".");
        }
        if (wordCount < 30) {
            fb.append(" Tip: expand with a concrete example or complexity trade-off (aim for 45–120 words).");
        }

        return new Evaluation(total, conceptScore, structureScore, matched, missed, fb.toString());
    }

    public static String gradeForScore(int score) {
        if (score >= 90) return "A+ Excellent";
        if (score >= 80) return "A Strong";
        if (score >= 70) return "B+ Solid";
        if (score >= 60) return "B Fair";
        if (score >= 45) return "C Developing";
        return "Needs Practice";
    }

    public static String sessionSummary(int overallScore, int answered, int skipped, String weakestCategory) {
        StringBuilder sb = new StringBuilder();
        if (overallScore >= 85) {
            sb.append("Outstanding mock performance! You demonstrated strong technical depth across ").append(answered).append(" questions.");
        } else if (overallScore >= 70) {
            sb.append("Good mock session. You answered ").append(answered).append(" questions with clear fundamentals.");
        } else if (overallScore >= 50) {
            sb.append("Encouraging progress. Review missed key points carefully to sharpen recall under time pressure.");
        } else {
            sb.append("Great baseline practice. Walk through the model answers and retry after marking weak topics for review.");
        }
        if (skipped > 0) {
            sb.append(" You skipped ").append(skipped).append(skipped == 1 ? " question." : " questions.");
        }
        if (weakestCategory != null && !weakestCategory.isBlank() && overallScore < 85) {
            sb.append(" Priority topic to strengthen next: ").append(weakestCategory).append(".");
        }
        return sb.toString();
    }

    private static boolean coversPoint(String keyPoint, String normalizedAnswer, Set<String> answerTokens) {
        String kpNorm = normalize(keyPoint);
        if (kpNorm.isBlank()) return false;
        if (normalizedAnswer.contains(kpNorm)) return true;

        List<String> kpTokens = new ArrayList<>();
        for (String tok : tokenize(kpNorm)) {
            if (!STOP_WORDS.contains(tok) && tok.length() >= 2) {
                kpTokens.add(tok);
            }
        }
        if (kpTokens.isEmpty()) return false;

        int hits = 0;
        for (String tok : kpTokens) {
            if (tokenMatches(tok, answerTokens, normalizedAnswer)) {
                hits++;
            }
        }
        double threshold = kpTokens.size() <= 2 ? 0.5 : 0.45;
        return ((double) hits / kpTokens.size()) >= threshold;
    }

    private static boolean tokenMatches(String target, Set<String> answerTokens, String normalizedAnswer) {
        if (answerTokens.contains(target)) return true;
        // Handle simple stem/substring matches for technical terms (length >= 4)
        if (target.length() >= 4) {
            String prefix = target.substring(0, Math.min(target.length(), target.length() >= 6 ? 5 : 4));
            if (normalizedAnswer.contains(prefix)) return true;
            for (String at : answerTokens) {
                if (at.length() >= 4 && (at.startsWith(prefix) || target.startsWith(at))) {
                    return true;
                }
            }
        }
        return false;
    }

    private static String normalize(String text) {
        return text.toLowerCase(Locale.ROOT)
                .replace("o(n^2)", "o(n2)")
                .replace("o(log n)", "o(logn)")
                .replace("b+", "bplus")
                .replaceAll("\\s+", " ")
                .trim();
    }

    private static Set<String> tokenize(String normalized) {
        Set<String> tokens = new HashSet<>();
        for (String part : NON_ALNUM.split(normalized)) {
            if (!part.isBlank()) {
                tokens.add(part);
            }
        }
        return tokens;
    }
}
