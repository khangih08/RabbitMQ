package com.example.registration.service;

import com.example.common.config.RabbitMQConfig;
import com.example.common.dto.CourseRegistrationEvent;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.stereotype.Service;

import java.util.UUID;

@Service
public class RegistrationPublisher {

    private final RabbitTemplate rabbitTemplate;

    public RegistrationPublisher(RabbitTemplate rabbitTemplate) {
        this.rabbitTemplate = rabbitTemplate;
    }

    /**
     * Gửi sự kiện đăng ký môn học lên Fanout Exchange "course_registration".
     * Nếu notificationId chưa được truyền vào, hệ thống tự sinh UUID duy nhất.
     */
    public CourseRegistrationEvent publish(CourseRegistrationEvent event) {
        if (event.getNotificationId() == null || event.getNotificationId().isBlank()) {
            event.setNotificationId(UUID.randomUUID().toString());
        }

        // Với Fanout Exchange, routingKey được bỏ qua nên để chuỗi rỗng ""
        rabbitTemplate.convertAndSend(RabbitMQConfig.EXCHANGE, "", event);

        System.out.println("[DANG KY] Da gui thong bao: " + event.getNotificationId()
                + " | Sinh vien: " + event.getStudentId()
                + " | Mon hoc: " + event.getCourseId()
                + " | Tin chi: " + event.getCredits());

        return event;
    }
}
