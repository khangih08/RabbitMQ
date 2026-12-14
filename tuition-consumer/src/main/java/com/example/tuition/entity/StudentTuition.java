package com.example.tuition.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

/**
 * Bảng lưu tổng học phí lũy kế của từng sinh viên.
 */
@Entity
@Table(name = "student_tuition")
public class StudentTuition {

    @Id
    @Column(name = "student_id", nullable = false)
    private String studentId;

    @Column(name = "total_tuition", nullable = false)
    private long totalTuition;

    public StudentTuition() {
    }

    public StudentTuition(String studentId, long totalTuition) {
        this.studentId = studentId;
        this.totalTuition = totalTuition;
    }

    public String getStudentId() {
        return studentId;
    }

    public void setStudentId(String studentId) {
        this.studentId = studentId;
    }

    public long getTotalTuition() {
        return totalTuition;
    }

    public void setTotalTuition(long totalTuition) {
        this.totalTuition = totalTuition;
    }
}

