package com.interviewmentor.model;

import java.util.LinkedHashMap;
import java.util.Map;

public class ActivityEntry {
    public long id;
    public long userId;
    public String activityDate; // YYYY-MM-DD
    public String activityType; // question_mastered | question_review | mock_completed | note_saved
    public Integer score;
    public String detail;
    public String createdAt;

    public Map<String, Object> toMap() {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("id", id);
        m.put("activityDate", activityDate);
        m.put("activityType", activityType);
        m.put("score", score);
        m.put("detail", detail);
        m.put("createdAt", createdAt);
        return m;
    }
}
