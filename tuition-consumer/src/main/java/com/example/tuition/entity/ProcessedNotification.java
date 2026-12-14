package com.example.tuition.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import java.time.LocalDateTime;

/**
 * Bảng lưu lịch sử các notification_id đã xử lý để đảm bảo tính Idempotency (chống cộng trùng học phí).
 */
@Entity
@Table(name = "processed_notifications")
public class ProcessedNotification {

    @Id
    @Column(name = "notification_id", nullable = false, updatable = false)
    private String notificationId;

    @Column(name = "student_id", nullable = false)
    private String studentId;

    @Column(name = "processed_at", nullable = false)
    private LocalDateTime processedAt;

    public ProcessedNotification() {
    }

    public ProcessedNotification(String notificationId, String studentId, LocalDateTime processedAt) {
        this.notificationId = notificationId;
        this.studentId = studentId;
        this.processedAt = processedAt;
    }

    public String getNotificationId() {
        return notificationId;
    }

    public void setNotificationId(String notificationId) {
        this.notificationId = notificationId;
    }

    public String getStudentId() {
        return studentId;
    }

    public void setStudentId(String studentId) {
        this.studentId = studentId;
    }

    public LocalDateTime getProcessedAt() {
        return processedAt;
    }

    public void setProcessedAt(LocalDateTime processedAt) {
        this.processedAt = processedAt;
    }
}

