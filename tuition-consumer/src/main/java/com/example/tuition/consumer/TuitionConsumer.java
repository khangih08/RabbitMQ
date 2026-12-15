package com.example.tuition.consumer;

import com.example.common.config.RabbitMQConfig;
import com.example.common.dto.CourseRegistrationEvent;
import com.example.tuition.service.TuitionService;
import com.rabbitmq.client.Channel;
import org.springframework.amqp.rabbit.annotation.RabbitListener;
import org.springframework.amqp.support.AmqpHeaders;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.messaging.handler.annotation.Header;
import org.springframework.stereotype.Component;

import java.io.IOException;

@Component
public class TuitionConsumer {

    private final TuitionService tuitionService;

    public TuitionConsumer(TuitionService tuitionService) {
        this.tuitionService = tuitionService;
    }

    /**
     * Mặc định lắng nghe "tuition_queue", khi chạy profile "competing" sẽ chuyển sang "shared_queue".
     * Sử dụng Manual ACK: chỉ gửi ACK lên RabbitMQ sau khi Transaction DB trong TuitionService đã commit thành công.
     */
    @RabbitListener(queues = "${app.consumer.queue:" + RabbitMQConfig.TUITION_QUEUE + "}")
    public void receive(
            CourseRegistrationEvent event,
            Channel channel,
            @Header(AmqpHeaders.DELIVERY_TAG) long deliveryTag,
            @Header(AmqpHeaders.CONSUMER_QUEUE) String consumerQueue) throws IOException {
        try {
            System.out.println("[TUITION CONSUMER | Queue: " + consumerQueue + "] Nhan thong bao: " + event.getNotificationId());
            tuitionService.processTuition(event);
            // Xác nhận (ACK) sau khi xử lý và lưu DB thành công
            channel.basicAck(deliveryTag, false);
        } catch (DataIntegrityViolationException duplicateEx) {
            // Phòng vệ khi hai luồng xử lý đồng thời cùng một notification_id (vi phạm PRIMARY KEY)
            System.out.println("[BO QUA TRUNG LAP DONG THOI] Thong bao da ton tai: " + event.getNotificationId());
            channel.basicAck(deliveryTag, false);
        } catch (Exception ex) {
            System.err.println("Loi khi xu ly hoc phi cho thong bao " + event.getNotificationId() + ": " + ex.getMessage());
            // NACK và requeue=true để message không bị mất khi DB gặp sự cố tạm thời
            channel.basicNack(deliveryTag, false, true);
        }
    }
}
