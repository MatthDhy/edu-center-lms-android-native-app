package com.example.celehub.Model;

import java.util.List;

public class AttendanceMatrixResponse {
    private Long courseId;
    private String courseName;
    private List<MatrixSession> sessions;
    private List<MatrixStudent> students;
    private double avgAttendanceRate;
    private int warningCount;

    public Long getCourseId() { return courseId; }
    public String getCourseName() { return courseName; }
    public List<MatrixSession> getSessions() { return sessions; }
    public List<MatrixStudent> getStudents() { return students; }
    public double getAvgAttendanceRate() { return avgAttendanceRate; }
    public int getWarningCount() { return warningCount; }

    public static class MatrixSession {
        private Long id;
        private String startTime;
        public Long getId() { return id; }
        public String getStartTime() { return startTime; }
    }

    public static class MatrixStudent {
        private Long studentId;
        private String fullName;
        private List<String> cells;
        private int present;
        private int late;
        private int excused;
        private int absent;
        private double absentRate;
        private boolean warning;

        public Long getStudentId() { return studentId; }
        public String getFullName() { return fullName; }
        public List<String> getCells() { return cells; }
        public int getPresent() { return present; }
        public int getLate() { return late; }
        public int getExcused() { return excused; }
        public int getAbsent() { return absent; }
        public double getAbsentRate() { return absentRate; }
        public boolean isWarning() { return warning; }
    }
}
