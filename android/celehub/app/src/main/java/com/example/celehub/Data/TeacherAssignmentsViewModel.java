package com.example.celehub.Data;

import androidx.lifecycle.ViewModel;

import com.example.celehub.Model.GradeRow;

import java.util.ArrayList;
import java.util.List;

/**
 * Lưu trạng thái tab/lớp đang chọn của giảng viên và hàng đợi chấm bài theo vòng đời Activity
 * (tránh dùng biến static không reset khi đổi tài khoản và tránh nhét JSON lớn vào Bundle).
 */
public class TeacherAssignmentsViewModel extends ViewModel {

    private int lastTab = 0;
    private long lastCourseId = -1L;
    private final List<GradeRow> gradeQueue = new ArrayList<>();

    public int getLastTab() {
        return lastTab;
    }

    public void setLastTab(int lastTab) {
        this.lastTab = lastTab;
    }

    public long getLastCourseId() {
        return lastCourseId;
    }

    public void setLastCourseId(long lastCourseId) {
        this.lastCourseId = lastCourseId;
    }

    public List<GradeRow> getGradeQueue() {
        return gradeQueue;
    }

    public void setGradeQueue(List<GradeRow> rows) {
        gradeQueue.clear();
        if (rows != null) {
            gradeQueue.addAll(rows);
        }
    }
}
