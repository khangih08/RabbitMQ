# BÁO CÁO KẾT QUẢ THỰC HÀNH: MÔ HÌNH PUBLISHER–SUBSCRIBER VỚI RABBITMQ & SPRING AMQP

---

## Câu 1: Đăng ký một môn, cả 3 Subscriber có nhận được thông báo không?

### 1. Kết quả kiểm thử
**CÓ.** Khi gửi một sự kiện đăng ký môn học duy nhất (`MSG001`, sinh viên `SV001`, môn `INT001`, `3` tín chỉ) từ `registration-service`, cả ba chương trình nhận độc lập (`email-consumer`, `tuition-consumer`, `schedule-consumer`) đều nhận được bản sao của sự kiện và xử lý song song công việc riêng:
- **Email Consumer:** In thông báo xác nhận gửi email cho `SV001` với mã `MSG001`, môn `INT001`.
- **Tuition Consumer:** Tính học phí `3 x 500.000 = 1.500.000 VND`, lưu bản ghi `MSG001` vào bảng `processed_notifications` và cập nhật bảng `student_tuition`.
- **Schedule Consumer:** Cập nhật danh sách môn học trong bộ nhớ của `SV001` thành `[INT001]`.

### 2. Giải thích kiến trúc RabbitMQ
- `RegistrationPublisher` không gửi message trực tiếp tới bất kỳ Queue nào mà gửi lên **Fanout Exchange** `course_registration` (với `routingKey = ""`).
- Đặc tính của **Fanout Exchange** là bỏ qua `routingKey` và **nhân bản (broadcast)** message tới tất cả các Queue đang có Binding với Exchange đó (`email_queue`, `tuition_queue`, `schedule_queue`).
- Vì mỗi Subscriber lắng nghe trên một Queue độc lập của riêng mình, nên một message gốc từ Publisher được nhân bản thành 3 bản sao độc lập cho cả 3 Subscriber xử lý.

### 3. Minh chứng thực tế
- Kết quả trên Email Consumer:
  ![Email Consumer](evidence/question-1/email.png)
- Kết quả trên Tuition Consumer:
  ![Tuition Consumer](evidence/question-1/tuition.png)
- Kết quả trên Schedule Consumer:
  ![Schedule Consumer](evidence/question-1/schedule.png)
- Cấu hình Bindings trên RabbitMQ Management UI:
  ![RabbitMQ Bindings](evidence/question-1/rabbitmq-bindings.png)

---

## Câu 2: Nếu cả 3 chương trình cùng đọc một Queue thì chuyện gì xảy ra?

### 1. Kết quả kiểm thử
Khi chuyển cả 3 Consumer sang lắng nghe chung một Queue (`shared_queue`) được bind vào `course_registration` và gửi liên tiếp 9 message (`MSG001` → `MSG009`):
- **Không một Consumer nào nhận đủ cả 9 message.**
- Thay vào đó, 9 message được chia luân phiên cho 3 Consumer (ví dụ với `prefetch = 1`: mỗi Consumer chỉ nhận khoảng 3 message khác nhau, tổng số message cả 3 nhận cộng lại mới bằng 9).
- Hệ quả nghiệp vụ: Sinh viên gửi 1 đăng ký nhưng lúc thì chỉ nhận được Email mà không được tính học phí/lịch học, lúc thì chỉ được tính học phí mà không có Email hoặc thời khóa biểu — **vi phạm mục tiêu của mô hình Publish/Subscribe**.

### 2. Giải thích kiến trúc RabbitMQ
- Trong RabbitMQ, một Queue đóng vai trò là một hàng đợi công việc đơn lẻ: mỗi message nằm trong một Queue **chỉ được giao cho duy nhất một Consumer** đang kết nối tới Queue đó.
- Khi nhiều Consumer cùng đọc một Queue, RabbitMQ tự động áp dụng mẫu **Competing Consumers (Work Queue)** với thuật toán phân phối **Round-Robin** (kết hợp `prefetch` để cân bằng tải).
- Mô hình dùng chung một Queue phù hợp khi cần **nhân bản nhiều instance của cùng một service** (ví dụ 3 instance `EmailConsumer` cùng đọc `email_queue` để tăng tốc gửi email), nhưng **tuyệt đối không dùng chung một Queue cho các service khác nghiệp vụ**.

### 3. Minh chứng thực tế
- Phân phối message theo cơ chế Competing Consumers trên 3 terminal:
  ![Competing Consumers](evidence/question-2/competing-consumers.png)

---

## Câu 3: Tắt Tuition Consumer, đăng ký 5 môn rồi bật lại. Có nhận đủ 5 message không?

### 1. Kết quả kiểm thử
**CÓ.** Khi tắt `tuition-consumer` và giữ `email-consumer`, `schedule-consumer` hoạt động bình thường, sau đó gửi 5 sự kiện đăng ký môn (`INT001`: 3 TC, `INT002`: 2 TC, `INT003`: 4 TC, `INT004`: 3 TC, `INT005`: 2 TC):
1. `email-consumer` và `schedule-consumer` xử lý ngay lập tức cả 5 sự kiện (không bị ảnh hưởng bởi việc `tuition-consumer` đang tắt).
2. Trên RabbitMQ Management UI, `tuition_queue` lưu giữ đầy đủ **5 message ở trạng thái `Ready`**.
3. Ngay khi khởi động lại `tuition-consumer`, ứng dụng nhận đủ cả 5 message theo thứ tự và tính tổng học phí chính xác bằng **14 tín chỉ × 500.000 = 7.000.000 VND**.

### 2. Giải thích kiến trúc RabbitMQ
Khả năng lưu giữ và phục hồi message khi Consumer offline dựa trên sự kết hợp của 3 cơ chế:
1. **Durable Queue (`durable = true`):** Đảm bảo định nghĩa (metadata) của `tuition_queue` tồn tại bền vững trên Broker kể cả khi không có Consumer nào đang kết nối hoặc khi RabbitMQ khởi động lại.
2. **Persistent Message (`DeliveryMode = PERSISTENT / 2`):** `Jackson2JsonMessageConverter` trong Spring AMQP mặc định đánh dấu message là persistent để RabbitMQ ghi nội dung message xuống đĩa thay vì chỉ giữ trên RAM. *(Lưu ý: Durable Queue và Persistent Message bổ sung cho nhau — Queue durable mà message transient thì khởi động lại Broker vẫn mất message; ngược lại message persistent đặt trong non-durable queue thì mất cả queue lẫn message khi Broker restart).*
3. **Cơ chế ACK (`Manual ACK`):** Message chỉ bị xóa khỏi `tuition_queue` sau khi Consumer xử lý xong và gửi tín hiệu `basicAck` về cho RabbitMQ. Khi Consumer đang tắt, chưa có ACK nào được gửi nên 5 message vẫn nằm an toàn ở trạng thái `Ready`.

### 3. Minh chứng thực tế
- Hàng đợi `tuition_queue` giữ 5 message ở trạng thái `Ready` khi Consumer offline:
  ![Queue Ready 5 Messages](evidence/question-3/queue-ready-5-messages.png)
- `tuition-consumer` nhận đủ 5 message và tính tổng học phí `7.000.000 VND` sau khi bật lại:
  ![Tuition After Restart](evidence/question-3/tuition-after-restart.png)

---

## Câu 4: Muốn thêm chương trình Thống kê sĩ số có phải sửa Registration Service không?

### 1. Kết quả kiểm thử
**KHÔNG CẦN SỬA `registration-service`.**
- Giữ nguyên hoàn toàn mã nguồn và tiến trình đang chạy của `registration-service`.
- Khởi động thêm module `stats-consumer`: chương trình này tự khai báo `stats_queue` và tạo Binding nối vào `course_registration` (`FanoutExchange`).
- Khi gửi 2 sự kiện đăng ký môn `INT001` từ `SV001` và `SV002`, `stats-consumer` tự động nhận cả 2 bản sao thông báo và in kết quả:
  `Mon INT001 co 2 luot dang ky.`

### 2. Giải thích kiến trúc RabbitMQ
- Mô hình Publish/Subscribe với Fanout Exchange tạo ra tính **Loose Coupling (liên kết lỏng)** hoàn toàn giữa Publisher và các Subscriber:
  - Publisher chỉ biết duy nhất tên Exchange (`course_registration`) và cấu trúc sự kiện (`CourseRegistrationEvent`), hoàn toàn không biết có bao nhiêu Queue hay những Subscriber nào đang lắng nghe phía sau.
  - Khi cần mở rộng hệ thống (thêm dịch vụ Thống kê, Audit Log, Push Notification...), dịch vụ mới chỉ cần tự tạo Queue riêng và bind vào Fanout Exchange hiện có. Hệ thống tuân thủ chặt chẽ nguyên lý **Open/Closed Principle (OCP)**: mở rộng tính năng mới mà không phải sửa đổi mã nguồn thành phần phát sự kiện.

### 3. Minh chứng thực tế
- Kết quả đếm lượt đăng ký trên `stats-consumer`:
  ![Stats Consumer](evidence/question-4/stats-consumer.png)
- Binding mới của `stats_queue` trên RabbitMQ Management UI:
  ![New Subscriber Binding](evidence/question-4/new-subscriber-binding.png)

---

## Câu 5: Nếu một `notification_id` được gửi hai lần, học phí có bị cộng hai lần không?

### 1. Kết quả kiểm thử
**KHÔNG BỊ CỘNG HAI LẦN.**
- **Lần 1:** Gửi message có `notificationId = "MSG001"` (`SV001`, `INT001`, `3` tín chỉ) → `tuition-consumer` tính và lưu tổng học phí của `SV001` là **1.500.000 VND**, đồng thời ghi `MSG001` vào bảng `processed_notifications`.
- **Lần 2:** Gửi lại message có cùng `notificationId = "MSG001"` → `tuition-consumer` phát hiện `MSG001` đã tồn tại trong `processed_notifications`, in cảnh báo bỏ qua message trùng lặp và gửi `ACK` để giải phóng message khỏi Queue. Tổng học phí của `SV001` vẫn giữ nguyên **1.500.000 VND**.
- **Lần 3 (sau khi tắt và bật lại `tuition-consumer`):** Do H2 Database chạy ở chế độ **lưu file bền vững** (`jdbc:h2:file:./data/tuition-db`), lịch sử `processed_notifications` không bị mất khi khởi động lại ứng dụng. Gửi `MSG001` lần thứ ba vẫn được phát hiện trùng và tổng học phí tiếp tục giữ nguyên **1.500.000 VND**.

### 2. Giải thích kiến trúc & Cơ chế Idempotency
Trong hệ thống phân tán dùng Message Broker, cơ chế truyền tin phổ biến là **At-least-once delivery** (một message có thể được gửi lại nếu mạng chập chờn trước khi ACK về tới Broker, hoặc do phía client/publisher retry). Do đó Consumer xử lý tài chính bắt buộc phải thiết kế **Idempotent Consumer** (xử lý 1 lần hay N lần cùng một thông báo đều cho ra trạng thái dữ liệu như nhau):
1. **Bảng khử trùng (`processed_notifications`):** Đặt `notification_id` làm **PRIMARY KEY** (`UNIQUE`, `NOT NULL`).
2. **Xử lý nguyên tử (`@Transactional`):** Việc kiểm tra tồn tại, ghi nhận `notification_id` (`saveAndFlush`) và cộng dồn `total_tuition` trong bảng `student_tuition` diễn ra trong **cùng một Database Transaction**. Nếu có lỗi ở bất kỳ bước nào, cả hai bảng cùng rollback; nếu hai luồng xử lý đồng thời cùng một `notification_id`, ràng buộc khóa chính của DB sẽ chặn luồng thứ hai (`DataIntegrityViolationException`).
3. **Manual ACK sau khi Commit:** `TuitionConsumer` chỉ gọi `channel.basicAck` sau khi phương thức `@Transactional` của `TuitionService` hoàn tất và commit xuống đĩa thành công.

### 3. Minh chứng thực tế
- Log phát hiện và bỏ qua message trùng `notificationId` trên `tuition-consumer`:
  ![Duplicate Message](evidence/question-5/duplicate-message.png)
- Dữ liệu hai bảng `PROCESSED_NOTIFICATIONS` và `STUDENT_TUITION` trên H2 Console:
  ![Tuition Database](evidence/question-5/tuition-database.png)

---

## Tổng kết

| Câu hỏi | Nội dung kiểm chứng | Kết luận |
|---|---|---|
| Câu 1 | 1 sự kiện → 3 Subscriber độc lập | Cả 3 Subscriber đều nhận và xử lý độc lập nhờ Fanout Exchange + 3 Queue riêng |
| Câu 2 | 3 Consumer dùng chung `shared_queue` | Xảy ra Competing Consumers (chia tải Round-Robin), mỗi message chỉ 1 Consumer nhận |
| Câu 3 | Consumer offline khi có 5 đăng ký mới | Nhận đủ 5 message (7.000.000 VND) khi bật lại nhờ Durable Queue + Persistent Message + ACK |
| Câu 4 | Thêm `stats-consumer` thống kê sĩ số | Hoàn toàn không cần sửa `registration-service` nhờ tính Loose Coupling của Pub/Sub |
| Câu 5 | Gửi trùng `notification_id` nhiều lần | Học phí không bị cộng trùng nhờ bảng `processed_notifications` (PK) + `@Transactional` |

