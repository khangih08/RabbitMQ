package com.example.common.dto;

import java.io.Serializable;

/**
 * DTO sự kiện đăng ký môn học được tuần tự hóa thành JSON gửi qua RabbitMQ.
 */
public class CourseRegistrationEvent implements Serializable {

    private String notificationId;
    private String studentId;
    private String courseId;
    private int credits;

    public CourseRegistrationEvent() {
    }

    public CourseRegistrationEvent(String notificationId, String studentId, String courseId, int credits) {
        this.notificationId = notificationId;
        this.studentId = studentId;
        this.courseId = courseId;
        this.credits = credits;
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

    public String getCourseId() {
        return courseId;
    }

    public void setCourseId(String courseId) {
        this.courseId = courseId;
    }

    public int getCredits() {
        return credits;
    }

    public void setCredits(int credits) {
        this.credits = credits;
    }

    @Override
    public String toString() {
        return "CourseRegistrationEvent{" +
                "notificationId='" + notificationId + '\'' +
                ", studentId='" + studentId + '\'' +
                ", courseId='" + courseId + '\'' +
                ", credits=" + credits +
                '}';
    }
}

