package com.example.schedule.consumer;

import com.example.common.config.RabbitMQConfig;
import com.example.common.dto.CourseRegistrationEvent;
import org.springframework.amqp.rabbit.annotation.RabbitListener;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CopyOnWriteArrayList;

@Component
public class ScheduleConsumer {

    // Lưu trữ danh sách môn học theo từng sinh viên trong bộ nhớ (mô phỏng)
    private final Map<String, CopyOnWriteArrayList<String>> studentSchedules = new ConcurrentHashMap<>();

    @RabbitListener(queues = "${app.consumer.queue:" + RabbitMQConfig.SCHEDULE_QUEUE + "}")
    public void receive(CourseRegistrationEvent event) {
        CopyOnWriteArrayList<String> courses = studentSchedules.computeIfAbsent(
                event.getStudentId(),
                key -> new CopyOnWriteArrayList<>()
        );
        courses.addIfAbsent(event.getCourseId());

        System.out.println("----------------------------------------");
        System.out.println("Cap nhat thoi khoa bieu cho sinh vien: " + event.getStudentId());
        System.out.println("Ma thong bao: " + event.getNotificationId()
                + " | Mon dang ky: " + event.getCourseId()
                + " (" + event.getCredits() + " tin chi)");
        System.out.println("Danh sach mon hoc hien tai cua " + event.getStudentId() + ": " + List.copyOf(courses));
        System.out.println("----------------------------------------");
    }
}

