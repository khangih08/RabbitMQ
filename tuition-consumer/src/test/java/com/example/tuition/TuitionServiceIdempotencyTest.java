package com.example.tuition;

import com.example.common.dto.CourseRegistrationEvent;
import com.example.tuition.entity.StudentTuition;
import com.example.tuition.repository.ProcessedNotificationRepository;
import com.example.tuition.repository.StudentTuitionRepository;
import com.example.tuition.service.TuitionService;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;
import org.springframework.context.annotation.Import;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

@DataJpaTest
@Import(TuitionService.class)
class TuitionServiceIdempotencyTest {

    @Autowired
    private TuitionService tuitionService;

    @Autowired
    private StudentTuitionRepository studentTuitionRepository;

    @Autowired
    private ProcessedNotificationRepository processedNotificationRepository;

    @Test
    @DisplayName("Câu 3: Tính tổng học phí 5 môn (14 tín chỉ = 7.000.000 VND)")
    void shouldAccumulateFiveCoursesCorrectly() {
        List<CourseRegistrationEvent> events = List.of(
                new CourseRegistrationEvent("MSG_Q3_1", "SV001", "INT001", 3),
                new CourseRegistrationEvent("MSG_Q3_2", "SV001", "INT002", 2),
                new CourseRegistrationEvent("MSG_Q3_3", "SV001", "INT003", 4),
                new CourseRegistrationEvent("MSG_Q3_4", "SV001", "INT004", 3),
                new CourseRegistrationEvent("MSG_Q3_5", "SV001", "INT005", 2)
        );

        for (CourseRegistrationEvent event : events) {
            assertThat(tuitionService.processTuition(event)).isTrue();
        }

        StudentTuition tuition = studentTuitionRepository.findById("SV001").orElseThrow();
        assertThat(tuition.getTotalTuition()).isEqualTo(7_000_000L);
        assertThat(processedNotificationRepository.count()).isEqualTo(5);
    }

    @Test
    @DisplayName("Câu 5: Chống cộng trùng học phí khi nhận cùng một notificationId nhiều lần (Idempotency)")
    void shouldIgnoreDuplicateNotificationId() {
        CourseRegistrationEvent firstAttempt = new CourseRegistrationEvent("MSG001", "SV001", "INT001", 3);
        CourseRegistrationEvent secondAttempt = new CourseRegistrationEvent("MSG001", "SV001", "INT001", 3);

        boolean firstProcessed = tuitionService.processTuition(firstAttempt);
        boolean secondProcessed = tuitionService.processTuition(secondAttempt);

        assertThat(firstProcessed).isTrue();
        assertThat(secondProcessed).isFalse();

        StudentTuition tuition = studentTuitionRepository.findById("SV001").orElseThrow();
        assertThat(tuition.getTotalTuition()).isEqualTo(1_500_000L);
        assertThat(processedNotificationRepository.existsById("MSG001")).isTrue();
    }
}

