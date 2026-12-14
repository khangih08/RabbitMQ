package com.example.tuition.service;

import com.example.common.dto.CourseRegistrationEvent;
import com.example.tuition.entity.ProcessedNotification;
import com.example.tuition.entity.StudentTuition;
import com.example.tuition.repository.ProcessedNotificationRepository;
import com.example.tuition.repository.StudentTuitionRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.text.NumberFormat;
import java.time.LocalDateTime;
import java.util.Locale;

@Service
public class TuitionService {

    public static final long FEE_PER_CREDIT = 500_000L;

    private final ProcessedNotificationRepository processedNotificationRepository;
    private final StudentTuitionRepository studentTuitionRepository;

    public TuitionService(
            ProcessedNotificationRepository processedNotificationRepository,
            StudentTuitionRepository studentTuitionRepository) {
        this.processedNotificationRepository = processedNotificationRepository;
        this.studentTuitionRepository = studentTuitionRepository;
    }

    /**
     * Tính và cập nhật học phí trong một Transaction gắn với cơ chế chống trùng Idempotency.
     *
     * @return true nếu message được xử lý mới; false nếu phát hiện trùng notificationId.
     */
    @Transactional
    public boolean processTuition(CourseRegistrationEvent event) {
        String notificationId = event.getNotificationId();
        String studentId = event.getStudentId();

        // 1. Kiểm tra notificationId đã tồn tại trong bảng processed_notifications chưa
        if (processedNotificationRepository.existsById(notificationId)) {
            long currentTotal = studentTuitionRepository.findById(studentId)
                    .map(StudentTuition::getTotalTuition)
                    .orElse(0L);
            System.out.println("----------------------------------------");
            System.out.println("[BO QUA TRUNG LAP] Thong bao " + notificationId + " da duoc xu ly truoc do!");
            System.out.println("Tong hoc phi cua sinh vien " + studentId + " giu nguyen: "
                    + formatCurrency(currentTotal) + " VND");
            System.out.println("----------------------------------------");
            return false;
        }

        // 2. Lưu ngay thông báo vào bảng processed_notifications (khóa chính notification_id bảo vệ đồng thời)
        ProcessedNotification processed = new ProcessedNotification(
                notificationId,
                studentId,
                LocalDateTime.now()
        );
        processedNotificationRepository.saveAndFlush(processed);

        // 3. Tính học phí môn học: Số tín chỉ x 500.000 VND
        long courseFee = event.getCredits() * FEE_PER_CREDIT;

        // 4. Cập nhật tổng học phí của sinh viên trong cùng Transaction
        StudentTuition studentTuition = studentTuitionRepository.findById(studentId)
                .orElseGet(() -> new StudentTuition(studentId, 0L));
        long updatedTotal = studentTuition.getTotalTuition() + courseFee;
        studentTuition.setTotalTuition(updatedTotal);
        studentTuitionRepository.save(studentTuition);

        System.out.println("----------------------------------------");
        System.out.println("Da tinh hoc phi cho sinh vien: " + studentId);
        System.out.println("Ma thong bao: " + notificationId
                + " | Mon hoc: " + event.getCourseId()
                + " | So tin chi: " + event.getCredits());
        System.out.println("Hoc phi mon nay: " + formatCurrency(courseFee) + " VND");
        System.out.println("Tong hoc phi hien tai cua " + studentId + ": " + formatCurrency(updatedTotal) + " VND");
        System.out.println("----------------------------------------");

        return true;
    }

    private String formatCurrency(long amount) {
        return NumberFormat.getNumberInstance(Locale.of("vi", "VN")).format(amount);
    }
}

