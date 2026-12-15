package com.example.stats.consumer;

import com.example.common.dto.CourseRegistrationEvent;
import com.example.stats.StatsConsumerApplication;
import com.rabbitmq.client.Channel;
import org.springframework.amqp.rabbit.annotation.RabbitListener;
import org.springframework.amqp.support.AmqpHeaders;
import org.springframework.messaging.handler.annotation.Header;
import org.springframework.stereotype.Component;

import java.io.IOException;
import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

@Component
public class StatsConsumer {

    // Dùng Set trong RAM để đếm số student_id khác nhau theo từng môn học (tránh đếm trùng cùng 1 sinh viên)
    private final Map<String, Set<String>> courseStudentSets = new ConcurrentHashMap<>();

    @RabbitListener(queues = StatsConsumerApplication.STATS_QUEUE)
    public void receive(
            CourseRegistrationEvent event,
            Channel channel,
            @Header(AmqpHeaders.DELIVERY_TAG) long deliveryTag,
            @Header(AmqpHeaders.CONSUMER_QUEUE) String consumerQueue) throws IOException {
        try {
            Set<String> students = courseStudentSets.computeIfAbsent(
                    event.getCourseId(),
                    key -> Collections.synchronizedSet(new LinkedHashSet<>())
            );
            students.add(event.getStudentId());

            String studentList;
            int count;
            synchronized (students) {
                count = students.size();
                studentList = String.join(", ", students);
            }

            System.out.println("----------------------------------------");
            System.out.println("[THONG KE | Queue: " + consumerQueue + "]");
            System.out.println("Ma thong bao: " + event.getNotificationId()
                    + " | Sinh vien: " + event.getStudentId()
                    + " | Mon hoc: " + event.getCourseId());
            System.out.println("Mon " + event.getCourseId() + ": si so " + count
                    + " sinh vien (" + studentList + ")");
            System.out.println("----------------------------------------");

            channel.basicAck(deliveryTag, false);
        } catch (Exception ex) {
            System.err.println("[THONG KE] Loi xu ly thong bao " + event.getNotificationId() + ": " + ex.getMessage());
            channel.basicNack(deliveryTag, false, true);
        }
    }
}
