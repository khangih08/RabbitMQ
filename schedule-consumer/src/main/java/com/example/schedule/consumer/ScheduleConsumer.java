package com.example.schedule.consumer;

import com.example.common.config.RabbitMQConfig;
import com.example.common.dto.CourseRegistrationEvent;
import com.rabbitmq.client.Channel;
import org.springframework.amqp.rabbit.annotation.RabbitListener;
import org.springframework.amqp.support.AmqpHeaders;
import org.springframework.messaging.handler.annotation.Header;
import org.springframework.stereotype.Component;

import java.io.IOException;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CopyOnWriteArrayList;

@Component
public class ScheduleConsumer {

    // Lưu trữ danh sách môn học theo từng sinh viên trong bộ nhớ (mô phỏng)
    private final Map<String, CopyOnWriteArrayList<String>> studentSchedules = new ConcurrentHashMap<>();

    /**
     * Mặc định lắng nghe "schedule_queue".
     * Khi chạy với profile "competing", app.consumer.queue chuyển sang "shared_queue".
     * Xác nhận (Manual ACK) chỉ được gửi sau khi cập nhật danh sách môn học thành công.
     */
    @RabbitListener(queues = "${app.consumer.queue:" + RabbitMQConfig.SCHEDULE_QUEUE + "}")
    public void receive(
            CourseRegistrationEvent event,
            Channel channel,
            @Header(AmqpHeaders.DELIVERY_TAG) long deliveryTag,
            @Header(AmqpHeaders.CONSUMER_QUEUE) String consumerQueue) throws IOException {
        try {
            CopyOnWriteArrayList<String> courses = studentSchedules.computeIfAbsent(
                    event.getStudentId(),
                    key -> new CopyOnWriteArrayList<>()
            );
            courses.addIfAbsent(event.getCourseId());

            System.out.println("----------------------------------------");
            System.out.println("[SCHEDULE CONSUMER | Queue: " + consumerQueue + "]");
            System.out.println("Cap nhat thoi khoa bieu cho sinh vien: " + event.getStudentId());
            System.out.println("Ma thong bao: " + event.getNotificationId()
                    + " | Mon dang ky: " + event.getCourseId()
                    + " (" + event.getCredits() + " tin chi)");
            System.out.println("Danh sach mon hoc hien tai cua " + event.getStudentId() + ": " + List.copyOf(courses));
            System.out.println("----------------------------------------");

            // Xác nhận (ACK) sau khi xử lý thành công
            channel.basicAck(deliveryTag, false);
        } catch (Exception ex) {
            System.err.println("[SCHEDULE CONSUMER] Loi xu ly thong bao " + event.getNotificationId() + ": " + ex.getMessage());
            channel.basicNack(deliveryTag, false, true);
        }
    }
}
