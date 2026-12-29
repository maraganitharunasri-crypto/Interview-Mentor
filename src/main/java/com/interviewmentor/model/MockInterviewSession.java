package com.interviewmentor.model;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

public class MockInterviewSession {
    public long id;
    public long userId;
    public String category = "All";
    public String difficulty = "Mixed";
    public int questionCount;
    public int timeLimitSec;
    public int totalDurationSec;
    public int overallScore;
    public String grade = "In Progress";
    public String summaryFeedback = "";
    public String status = "in_progress"; // in_progress | completed
    public String startedAt;
    public String completedAt;
    public List<Long> questionIds = new ArrayList<>();

    public Map<String, Object> toSummaryMap() {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("id", id);
        m.put("category", category);
        m.put("difficulty", difficulty);
        m.put("questionCount", questionCount);
        m.put("timeLimitSec", timeLimitSec);
        m.put("totalDurationSec", totalDurationSec);
        m.put("overallScore", overallScore);
        m.put("grade", grade);
        m.put("summaryFeedback", summaryFeedback == null ? "" : summaryFeedback);
        m.put("status", status);
        m.put("startedAt", startedAt);
        m.put("completedAt", completedAt);
        m.put("questionIds", questionIds);
        return m;
    }
}
