package com.example.celehub.Model;

/** GET /api/users/me/profile (khớp ProfileResponse.java của backend). */
public class ProfileResponse {
    private UserDto user;
    private StudentStats student;
    private TeacherStats teacher;

    public UserDto getUser() { return user; }
    public StudentStats getStudent() { return student; }
    public TeacherStats getTeacher() { return teacher; }

    public static class StudentStats {
        private long activeCourses;
        private int attended;
        private int held;
        private Double attendanceRate;

        public long getActiveCourses() { return activeCourses; }
        public int getAttended() { return attended; }
        public int getHeld() { return held; }
        public Double getAttendanceRate() { return attendanceRate; }
    }

    public static class TeacherStats {
        private long activeCourses;
        private long totalStudents;
        private long lessonsThisMonth;

        public long getActiveCourses() { return activeCourses; }
        public long getTotalStudents() { return totalStudents; }
        public long getLessonsThisMonth() { return lessonsThisMonth; }
    }
}
