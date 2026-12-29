package com.interviewmentor.model;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

public class Question {
    public long id;
    public String slug;
    public String title;
    public String category;
    public String difficulty;
    public String prompt;
    public String idealAnswer;
    public String codeSnippet;
    public String codeLanguage;
    public List<String> keyPoints = new ArrayList<>();
    public String followUp;
    public List<String> tags = new ArrayList<>();
    public int estimatedMinutes = 5;

    public Map<String, Object> toMap(UserQuestionProgress progress) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("id", id);
        m.put("slug", slug);
        m.put("title", title);
        m.put("category", category);
        m.put("difficulty", difficulty);
        m.put("prompt", prompt);
        m.put("idealAnswer", idealAnswer);
        m.put("codeSnippet", codeSnippet == null ? "" : codeSnippet);
        m.put("codeLanguage", codeLanguage == null ? "" : codeLanguage);
        m.put("keyPoints", keyPoints);
        m.put("followUp", followUp == null ? "" : followUp);
        m.put("tags", tags);
        m.put("estimatedMinutes", estimatedMinutes);
        if (progress != null) {
            m.put("status", progress.status);
            m.put("bookmarked", progress.bookmarked);
            m.put("personalNote", progress.personalNote == null ? "" : progress.personalNote);
            m.put("timesPracticed", progress.timesPracticed);
            m.put("lastScore", progress.lastScore);
        } else {
            m.put("status", "unseen");
            m.put("bookmarked", false);
            m.put("personalNote", "");
            m.put("timesPracticed", 0);
            m.put("lastScore", null);
        }
        return m;
    }

    public Map<String, Object> toPromptMap() {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("id", id);
        m.put("slug", slug);
        m.put("title", title);
        m.put("category", category);
        m.put("difficulty", difficulty);
        m.put("prompt", prompt);
        m.put("codeSnippet", codeSnippet == null ? "" : codeSnippet);
        m.put("codeLanguage", codeLanguage == null ? "" : codeLanguage);
        m.put("keyPointsCount", keyPoints.size());
        m.put("hintPoints", keyPoints.isEmpty() ? List.of() : List.of(keyPoints.get(0)));
        m.put("followUp", followUp == null ? "" : followUp);
        m.put("tags", tags);
        m.put("estimatedMinutes", estimatedMinutes);
        return m;
    }
}
