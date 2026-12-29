package com.interviewmentor.db;

import com.interviewmentor.model.*;

import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * Persistence contract implemented by both MySqlRepository (JDBC) and LocalFileRepository (fallback).
 */
public interface AppRepository {
    String backendMode(); // "mysql" or "local"
    String backendDescription();
    boolean isHealthy();

    void initialize();

    // Users & Auth
    Optional<User> findUserByEmail(String email);
    Optional<User> findUserById(long userId);
    User createUser(User user);
    User updateUserProfile(long userId, String fullName, String targetRole, String experienceLevel, int dailyGoal);
    void updateLastLogin(long userId);

    // Sessions
    void createSession(String token, long userId, String expiresAtIso);
    Optional<User> findUserBySessionToken(String token);
    void deleteSession(String token);

    // Questions
    List<Question> listAllQuestions();
    Optional<Question> findQuestionById(long questionId);
    long countQuestions();

    // Question Progress
    Map<Long, UserQuestionProgress> getProgressMapForUser(long userId);
    UserQuestionProgress upsertQuestionProgress(long userId, long questionId, String status, Boolean bookmarked, String personalNote, Integer lastScore, boolean incrementPractice);

    // Mock Interviews
    MockInterviewSession createMockSession(MockInterviewSession session);
    Optional<MockInterviewSession> findMockSession(long sessionId, long userId);
    List<MockInterviewSession> listMockSessionsForUser(long userId);
    MockInterviewAnswer saveMockAnswer(MockInterviewAnswer answer);
    List<MockInterviewAnswer> listMockAnswers(long sessionId);
    MockInterviewSession completeMockSession(MockInterviewSession session);
    void deleteMockSession(long sessionId, long userId);

    // Activity Log
    void logActivity(long userId, String activityDate, String activityType, Integer score, String detail);
    List<ActivityEntry> listActivityForUser(long userId, int limit);
}
