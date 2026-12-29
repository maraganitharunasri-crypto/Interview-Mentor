package com.interviewmentor.model;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

public class MockInterviewAnswer {
    public long id;
    public long sessionId;
    public long questionId;
    public int positionIndex;
    public String userAnswer = "";
    public int score = 0;
    public int conceptScore = 0;
    public int structureScore = 0;
    public List<String> matchedPoints = new ArrayList<>();
    public List<String> missedPoints = new ArrayList<>();
    public String feedback = "";
    public int timeSpentSec = 0;
    public boolean skipped = false;
    public String answeredAt;

    public Map<String, Object> toMap(Question question) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("id", id);
        m.put("sessionId", sessionId);
        m.put("questionId", questionId);
        m.put("positionIndex", positionIndex);
        m.put("userAnswer", userAnswer == null ? "" : userAnswer);
        m.put("score", score);
        m.put("conceptScore", conceptScore);
        m.put("structureScore", structureScore);
        m.put("matchedPoints", matchedPoints);
        m.put("missedPoints", missedPoints);
        m.put("feedback", feedback == null ? "" : feedback);
        m.put("timeSpentSec", timeSpentSec);
        m.put("skipped", skipped);
        m.put("answeredAt", answeredAt);
        if (question != null) {
            m.put("questionTitle", question.title);
            m.put("category", question.category);
            m.put("difficulty", question.difficulty);
            m.put("prompt", question.prompt);
            m.put("idealAnswer", question.idealAnswer);
            m.put("codeSnippet", question.codeSnippet == null ? "" : question.codeSnippet);
            m.put("codeLanguage", question.codeLanguage == null ? "" : question.codeLanguage);
            m.put("keyPoints", question.keyPoints);
            m.put("followUp", question.followUp == null ? "" : question.followUp);
        }
        return m;
    }
}
