package com.example.celehub.Model;

import java.util.List;

/** GET /api/home/teacher (khớp HomeTeacherResponse.java của backend). */
public class HomeTeacherResponse {
    private UserDto user;
    private long unreadNotifications;
    private LessonSummary nextLesson;
    private List<LessonSummary> todayLessons;
    private long pendingGradingCount;
    private long pendingLeaveCount;
    private long lessonsThisMonth;
    private List<SubmissionSummary> recentSubmissions;
    private List<TaskItem> upcomingTasks;
    private List<NotificationItem> recentNotifications;

    public UserDto getUser() { return user; }
    public long getUnreadNotifications() { return unreadNotifications; }
    public LessonSummary getNextLesson() { return nextLesson; }
    public List<LessonSummary> getTodayLessons() { return todayLessons; }
    public long getPendingGradingCount() { return pendingGradingCount; }
    public long getPendingLeaveCount() { return pendingLeaveCount; }
    public long getLessonsThisMonth() { return lessonsThisMonth; }
    public List<SubmissionSummary> getRecentSubmissions() { return recentSubmissions; }
    public List<TaskItem> getUpcomingTasks() { return upcomingTasks; }
    public List<NotificationItem> getRecentNotifications() { return recentNotifications; }

    public static class SubmissionSummary {
        private Long submissionId;
        private Long assignmentId;
        private String assignmentTitle;
        private String courseName;
        private String studentName;
        private String submittedAt;
        private boolean late;

        public Long getSubmissionId() { return submissionId; }
        public Long getAssignmentId() { return assignmentId; }
        public String getAssignmentTitle() { return assignmentTitle; }
        public String getCourseName() { return courseName; }
        public String getStudentName() { return studentName; }
        public String getSubmittedAt() { return submittedAt; }
        public boolean isLate() { return late; }
    }
}
