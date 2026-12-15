package com.example.email.consumer;

import com.example.common.config.RabbitMQConfig;
import com.example.common.dto.CourseRegistrationEvent;
import com.rabbitmq.client.Channel;
import org.springframework.amqp.rabbit.annotation.RabbitListener;
import org.springframework.amqp.support.AmqpHeaders;
import org.springframework.messaging.handler.annotation.Header;
import org.springframework.stereotype.Component;

import java.io.IOException;

@Component
public class EmailConsumer {

    /**
     * Mặc định lắng nghe "email_queue".
     * Khi chạy với profile "competing", app.consumer.queue chuyển sang "shared_queue".
     * Xác nhận (Manual ACK) chỉ được gửi sau khi xử lý xong message.
     */
    @RabbitListener(queues = "${app.consumer.queue:" + RabbitMQConfig.EMAIL_QUEUE + "}")
    public void receive(
            CourseRegistrationEvent event,
            Channel channel,
            @Header(AmqpHeaders.DELIVERY_TAG) long deliveryTag,
            @Header(AmqpHeaders.CONSUMER_QUEUE) String consumerQueue) throws IOException {
        try {
            System.out.println("----------------------------------------");
            System.out.println("[EMAIL CONSUMER | Queue: " + consumerQueue + "]");
            System.out.println("Da gui email cho sinh vien: " + event.getStudentId());
            System.out.println("Ma thong bao: " + event.getNotificationId());
            System.out.println("Mon hoc: " + event.getCourseId());
            System.out.println("----------------------------------------");

            // Xác nhận (ACK) sau khi xử lý thành công
            channel.basicAck(deliveryTag, false);
        } catch (Exception ex) {
            System.err.println("[EMAIL CONSUMER] Loi xu ly thong bao " + event.getNotificationId() + ": " + ex.getMessage());
            channel.basicNack(deliveryTag, false, true);
        }
    }
}
