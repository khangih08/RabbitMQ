package com.example.stats.consumer;

import com.example.common.dto.CourseRegistrationEvent;
import com.example.stats.StatsConsumerApplication;
import org.springframework.amqp.rabbit.annotation.RabbitListener;
import org.springframework.stereotype.Component;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicInteger;

@Component
public class StatsConsumer {

    private final Map<String, AtomicInteger> courseRegistrationCounts = new ConcurrentHashMap<>();

    @RabbitListener(queues = StatsConsumerApplication.STATS_QUEUE)
    public void receive(CourseRegistrationEvent event) {
        int currentCount = courseRegistrationCounts
                .computeIfAbsent(event.getCourseId(), key -> new AtomicInteger(0))
                .incrementAndGet();

        System.out.println("----------------------------------------");
        System.out.println("Thong ke dang ky moi -> Ma TB: " + event.getNotificationId()
                + " | Sinh vien: " + event.getStudentId()
                + " | Mon hoc: " + event.getCourseId());
        System.out.println("Mon " + event.getCourseId() + " co " + currentCount + " luot dang ky.");
        System.out.println("----------------------------------------");
    }
}

