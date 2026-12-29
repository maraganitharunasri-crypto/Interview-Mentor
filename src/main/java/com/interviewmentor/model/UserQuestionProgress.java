package com.interviewmentor.model;

public class UserQuestionProgress {
    public long userId;
    public long questionId;
    public String status = "unseen"; // unseen | review | mastered
    public boolean bookmarked = false;
    public String personalNote = "";
    public int timesPracticed = 0;
    public Integer lastScore = null;
    public String updatedAt;
}
