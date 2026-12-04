package com.example.celehub.Model;

import java.util.List;

/** GET /api/home/student (khớp HomeStudentResponse.java của backend). */
public class HomeStudentResponse {
    private UserDto user;
    private long unreadNotifications;
    private LessonSummary nextLesson;        // null nếu không còn buổi nào
    private AttendanceSummary attendance;    // rate = null nếu chưa có buổi nào diễn ra
    private List<TaskItem> upcomingTasks;    // tối đa 5, hạn gần nhất đứng đầu
    private List<NotificationItem> recentNotifications;   // tối đa 3, mới nhất đứng đầu

    public UserDto getUser() { return user; }
    public long getUnreadNotifications() { return unreadNotifications; }
    public LessonSummary getNextLesson() { return nextLesson; }
    public AttendanceSummary getAttendance() { return attendance; }
    public List<TaskItem> getUpcomingTasks() { return upcomingTasks; }
    public List<NotificationItem> getRecentNotifications() { return recentNotifications; }

    public static class AttendanceSummary {
        private long attended;
        private long held;
        private Double rate;

        public long getAttended() { return attended; }
        public long getHeld() { return held; }
        public Double getRate() { return rate; }
    }
}
