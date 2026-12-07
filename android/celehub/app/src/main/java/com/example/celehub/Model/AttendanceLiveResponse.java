package com.example.celehub.Model;

import java.util.List;

public class AttendanceLiveResponse {
    private AttendanceSessionItem session;
    private int presentCount;
    private int total;
    private List<LiveStudentItem> students;

    public AttendanceSessionItem getSession() { return session; }
    public int getPresentCount() { return presentCount; }
    public int getTotal() { return total; }
    public List<LiveStudentItem> getStudents() { return students; }
}
