package com.example.email.consumer;

import com.example.common.config.RabbitMQConfig;
import com.example.common.dto.CourseRegistrationEvent;
import org.springframework.amqp.rabbit.annotation.RabbitListener;
import org.springframework.stereotype.Component;

@Component
public class EmailConsumer {

    /**
     * Mặc định lắng nghe "email_queue".
     * Khi chạy với profile "competing" (kiểm thử Câu 2), thuộc tính app.consumer.queue sẽ chuyển sang "shared_queue".
     */
    @RabbitListener(queues = "${app.consumer.queue:" + RabbitMQConfig.EMAIL_QUEUE + "}")
    public void receive(CourseRegistrationEvent event) {
        System.out.println("----------------------------------------");
        System.out.println("Da gui email cho sinh vien: " + event.getStudentId());
        System.out.println("Ma thong bao: " + event.getNotificationId());
        System.out.println("Mon hoc: " + event.getCourseId());
        System.out.println("----------------------------------------");
    }
}

