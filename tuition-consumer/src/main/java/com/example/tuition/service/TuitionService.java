package com.example.tuition.service;

import com.example.common.dto.CourseRegistrationEvent;
import com.example.tuition.entity.ProcessedNotification;
import com.example.tuition.entity.StudentTuition;
import com.example.tuition.repository.ProcessedNotificationRepository;
import com.example.tuition.repository.StudentTuitionRepository;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;

@Service
public class TuitionService {

    public static final long FEE_PER_CREDIT = 500_000L;

    private final ProcessedNotificationRepository processedNotificationRepository;
    private final StudentTuitionRepository studentTuitionRepository;

    @Value("${app.tuition.idempotency-enabled:true}")
    private boolean idempotencyEnabled = true;

    public TuitionService(
            ProcessedNotificationRepository processedNotificationRepository,
            StudentTuitionRepository studentTuitionRepository) {
        this.processedNotificationRepository = processedNotificationRepository;
        this.studentTuitionRepository = studentTuitionRepository;
    }

    /**
     * Tính và cập nhật học phí trong một Transaction gắn với cơ chế chống trùng Idempotency.
     * Khi chạy profile "naive" (app.tuition.idempotency-enabled=false), bỏ qua bảng processed_notifications
     * để tái hiện lỗi cộng trùng học phí ở giai đoạn đầu Câu 5.
     *
     * @return true nếu message được xử lý mới; false nếu phát hiện trùng notificationId.
     */
    @Transactional
    public boolean processTuition(CourseRegistrationEvent event) {
        String notificationId = event.getNotificationId();
        String studentId = event.getStudentId();

        if (idempotencyEnabled) {
            // 1. Kiểm tra notificationId đã tồn tại trong bảng processed_notifications chưa
            if (processedNotificationRepository.existsById(notificationId)) {
                long currentTotal = studentTuitionRepository.findById(studentId)
                        .map(StudentTuition::getTotalTuition)
                        .orElse(0L);
                System.out.println("----------------------------------------");
                System.out.println("[HOC PHI] Bo qua thong bao trung lap: " + notificationId);
                System.out.println("Sinh vien: " + studentId + " | Tong hoc phi hien tai: " + currentTotal + " VND");
                System.out.println("----------------------------------------");
                return false;
            }

            // 2. Chèn notification_id (PRIMARY KEY) vào bảng processed_notifications trong cùng Transaction
            ProcessedNotification processed = new ProcessedNotification(
                    notificationId,
                    studentId,
                    LocalDateTime.now()
            );
            processedNotificationRepository.saveAndFlush(processed);
        }

        // 3. Tính học phí môn học: Số tín chỉ x 500000 VND
        long courseFee = event.getCredits() * FEE_PER_CREDIT;

        // 4. Cập nhật tổng học phí của sinh viên trong cùng Transaction
        StudentTuition studentTuition = studentTuitionRepository.findById(studentId)
                .orElseGet(() -> new StudentTuition(studentId, 0L));
        long updatedTotal = studentTuition.getTotalTuition() + courseFee;
        studentTuition.setTotalTuition(updatedTotal);
        studentTuitionRepository.save(studentTuition);

        System.out.println("----------------------------------------");
        System.out.println("[HOC PHI] Da tinh hoc phi cho sinh vien: " + studentId);
        System.out.println("Ma thong bao: " + notificationId
                + " | Mon hoc: " + event.getCourseId()
                + " | So tin chi: " + event.getCredits());
        System.out.println("Hoc phi cong them: " + courseFee + " VND | Tong hoc phi: " + updatedTotal + " VND");
        System.out.println("----------------------------------------");

        return true;
    }
}
