package com.interviewmentor.model;

import java.util.LinkedHashMap;
import java.util.Map;

public class User {
    public long id;
    public String fullName;
    public String email;
    public String passwordHash;
    public String passwordSalt;
    public String targetRole = "Software Engineer";
    public String experienceLevel = "Junior";
    public int dailyGoal = 3;
    public String createdAt;
    public String lastLoginAt;

    public Map<String, Object> toPublicMap() {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("id", id);
        m.put("fullName", fullName);
        m.put("email", email);
        m.put("targetRole", targetRole);
        m.put("experienceLevel", experienceLevel);
        m.put("dailyGoal", dailyGoal);
        m.put("createdAt", createdAt);
        m.put("lastLoginAt", lastLoginAt);
        return m;
    }
}
