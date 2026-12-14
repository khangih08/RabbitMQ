package com.example.registration.controller;

import com.example.common.dto.CourseRegistrationEvent;
import com.example.registration.service.RegistrationPublisher;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/registrations")
public class RegistrationController {

    private final RegistrationPublisher registrationPublisher;

    public RegistrationController(RegistrationPublisher registrationPublisher) {
        this.registrationPublisher = registrationPublisher;
    }

    /**
     * Đăng ký 1 môn học và gửi 1 sự kiện duy nhất lên Fanout Exchange.
     */
    @PostMapping
    public ResponseEntity<Map<String, Object>> registerCourse(@RequestBody CourseRegistrationEvent request) {
        CourseRegistrationEvent published = registrationPublisher.publish(request);
        return ResponseEntity.ok(Map.of(
                "message", "Dang ky mon hoc thanh cong va da phat su kien len RabbitMQ",
                "event", published
        ));
    }

    /**
     * Hỗ trợ gửi danh sách nhiều sự kiện đăng ký liên tiếp (tiện cho kiểm thử Câu 2, Câu 3, Câu 4).
     */
    @PostMapping("/batch")
    public ResponseEntity<Map<String, Object>> registerBatch(@RequestBody List<CourseRegistrationEvent> requests) {
        List<CourseRegistrationEvent> publishedEvents = requests.stream()
                .map(registrationPublisher::publish)
                .toList();
        return ResponseEntity.ok(Map.of(
                "count", publishedEvents.size(),
                "events", publishedEvents
        ));
    }

    @GetMapping("/health")
    public ResponseEntity<Map<String, String>> health() {
        return ResponseEntity.ok(Map.of("status", "UP", "service", "registration-service"));
    }
}

