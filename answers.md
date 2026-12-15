# BÁO CÁO KẾT QUẢ THỰC HÀNH: MÔ HÌNH PUBLISHER–SUBSCRIBER VỚI RABBITMQ & JAVA SPRING BOOT (SPRING AMQP)

---

## Câu 1: Đăng ký một môn, cả 3 Subscriber có nhận được thông báo không?

Khi sinh viên đăng ký một môn học thành công, `registration-service` chỉ gửi một sự kiện JSON duy nhất lên **Fanout Exchange** `course_registration` thông qua `RabbitTemplate`. Nhờ ba Queue độc lập (`email_queue`, `tuition_queue`, `schedule_queue`) cùng được bind vào `course_registration`, RabbitMQ nhân bản (broadcast) sự kiện thành 3 bản sao độc lập nên cả 3 chương trình nhận (`email-consumer`, `tuition-consumer`, `schedule-consumer`) đều nhận được thông báo và xử lý song song công việc riêng.

### Minh chứng thực tế
![Kết quả 3 Subscriber nhận thông báo độc lập ở Câu 1](evidence/question-1/q1-pubsub-terminals.png)

---

## Câu 2: Nếu cả ba chương trình cùng đọc một hàng đợi thì chuyện gì xảy ra? Vì sao?

Nếu cả ba chương trình cùng đọc từ một hàng đợi chung thì **mỗi thông báo đăng ký chỉ được giao cho đúng một chương trình** thay vì cả ba chương trình cùng nhận bản sao. Khi cấu hình cả ba subscriber chạy với profile `competing` để lắng nghe chung `shared_queue` và gửi 9 thông báo liên tiếp (`INT001` đến `INT009`), chương trình **Email** chỉ nhận được `INT001`, `INT004`, `INT007`, chương trình **Học phí** chỉ nhận `INT002`, `INT005`, `INT008` (tổng học phí chỉ tính thành `4500000 VND` thay vì `13500000 VND`), còn **Thời khóa biểu** chỉ nhận `INT003`, `INT006`, `INT009`.

Nguyên nhân là khi nhiều consumer gắn vào cùng một queue, RabbitMQ phân phối theo cơ chế **Competing Consumers** (cạnh tranh lấy việc), nên mỗi message sau khi được một consumer nhận và gọi `channel.basicAck(deliveryTag, false)` sẽ bị xóa khỏi queue. Trong lần chạy chụp ảnh này các message được chia `3/3/3` theo vòng tròn (Round-Robin) vì thông báo gửi tuần tự và các consumer đều cấu hình `spring.rabbitmq.listener.simple.prefetch=1` và xử lý xong trước khi message kế tiếp tới; tuy nhiên ở lần chạy thử gửi dồn dập (`250ms`/message), tỷ lệ thực tế bị lệch thành `4/2/3` do lần ghi H2 Database đầu tiên của `tuition-consumer` tốn thời gian hơn khiến `prefetch=1` chuyển lượt cho consumer đang rảnh — chứng tỏ Competing Consumers không đảm bảo luôn chia đều. Vì vậy mô hình Pub/Sub cho các nghiệp vụ khác nhau bắt buộc phải tách mỗi dịch vụ nhận ra một queue riêng.

### Các bước kiểm thử
1. Chạy cả ba subscriber (`email-consumer`, `tuition-consumer`, `schedule-consumer`) và `registration-service` với tham số `"-Dspring-boot.run.profiles=competing"` để cùng kết nối vào `shared_queue`.
2. Gửi liên tiếp 9 thông báo đăng ký từ `INT001` đến `INT009` (`3` tín chỉ, sinh viên `SV001`).
3. Quan sát danh sách môn học và `Ma thong bao` ở từng terminal.
4. Sau khi kiểm thử, xóa `shared_queue` và dừng profile `competing` để khôi phục kiến trúc 3 queue riêng.

### Kết quả thực tế
- Tổng cộng 9 thông báo gửi đi không bị trùng lặp giữa ba consumer, mỗi mã thông báo UUID chỉ xuất hiện ở duy nhất một terminal:
  - **Email (`email-consumer`) nhận 3 môn:** `INT001` (`bf3e53b1-25fa-426b-a910-9d7b48ded0f6`), `INT004` (`cba4ca68-5e95-4a80-b592-afc9f11aeeb8`), `INT007` (`71ffb71d-a139-489f-bf04-7698e8105ffe`).
  - **Học phí (`tuition-consumer`) nhận 3 môn:** `INT002` (`58d22111-6c85-47e0-91e8-79e17d6bc7c4`), `INT005` (`b7b7577b-9704-44a1-bfc2-095b3132848c`), `INT008` (`23906c96-748f-4f6e-88a4-b3992b013f4b`), tổng học phí chỉ đạt `4500000 VND`.
  - **Thời khóa biểu (`schedule-consumer`) nhận 3 môn:** `INT003` (`0da2c77c-a55e-4600-81fd-b4232f4de2ea`), `INT006` (`74f3ef87-cae1-4042-ba5f-aae4d12714d1`), `INT009` (`fd4271f0-3a60-4cee-8f57-9f5b3990eb90`).

![Kết quả 3 consumer cùng đọc shared_queue ở Câu 2](evidence/question-2/competing-consumers.png)

---

## Câu 3: Tắt Học phí, đăng ký 5 môn rồi bật lại: Học phí có nhận đủ 5 không? Nếu mất thì sửa thế nào?

Khi tắt chương trình Học phí (`tuition-consumer`), gửi 5 môn đăng ký rồi bật lại, **Học phí vẫn nhận đủ cả 5 thông báo và không bị mất môn nào**. Trong kiểm thử thực tế, chỉ cho chạy `email-consumer`, `schedule-consumer` và `registration-service`, tắt `tuition-consumer` rồi gửi 5 môn của `SV001`: `INT001` (3 tín chỉ), `INT002` (2 tín chỉ), `INT003` (4 tín chỉ), `INT004` (3 tín chỉ), `INT005` (2 tín chỉ). Trên RabbitMQ Management UI, `email_queue` và `schedule_queue` đã xử lý hết (`Ready: 0`), còn `tuition_queue` (có cờ `D` durable) giữ nguyên **5 message ở trạng thái `Ready`**; khi khởi động lại `tuition-consumer`, chương trình nhận lần lượt đủ 5 môn, tính tổng học phí `7000000 VND` và đưa `tuition_queue` về `0` nhờ `channel.basicAck`.

Trường hợp bị mất thông báo thường xảy ra nếu `tuition_queue` chưa được khai báo và bind vào exchange trước khi publisher gửi (consumer chưa từng chạy mà publisher lại không khai báo topology thông qua `RabbitAdmin` / `Declarables`), hoặc nếu dùng non-durable queue / non-persistent message khi broker bị khởi động lại, hoặc bật `AcknowledgeMode.NONE` (auto-ack phía broker) khi consumer bị sập giữa chừng. Cần phân biệt rõ việc **tắt consumer** (message vẫn nằm trong queue trên broker đang chạy) với việc **khởi động lại broker** (khi đó mới cần `durable = true` trên Queue và `MessageDeliveryMode.PERSISTENT` mặc định của `Jackson2JsonMessageConverter`; và ngay cả khi bật đủ các cờ này cùng Manual ACK vẫn chỉ giảm thiểu rủi ro mất dữ liệu chứ không đảm bảo tuyệt đối 100% trong mọi sự cố phần cứng hoặc khoảng thời gian trước khi RabbitMQ kịp fsync xuống đĩa, trừ khi kết hợp thêm Publisher Confirms và Quorum Queues).

### Các bước kiểm thử
1. Đảm bảo `tuition_queue` (`durable = true`) đã tồn tại và bind vào `course_registration` (đã được đảm bảo bởi `RabbitMQConfig` và `PublisherConfig` khai báo `AmqpAdmin.initialize()` ngay khi khởi động).
2. Dừng `tuition-consumer`, chỉ chạy `email-consumer`, `schedule-consumer` và `registration-service`.
3. Gửi 5 môn của `SV001`: `INT001` (3 TC), `INT002` (2 TC), `INT003` (4 TC), `INT004` (3 TC), `INT005` (2 TC).
4. Kiểm tra trang **Queues and Streams** trên RabbitMQ Management UI (`http://localhost:15672/#/queues`).
5. Khởi động lại `.\mvnw.cmd -pl tuition-consumer spring-boot:run` và kiểm tra lại trạng thái queue bằng `docker exec rabbit rabbitmqctl list_queues`.

### Kết quả thực tế
- Trên RabbitMQ Management UI, `tuition_queue` hiển thị cờ bền vững (`D`), `Ready: 5`, `Unacked: 0`, `Total: 5` (trong khi `email_queue` và `schedule_queue` đều có `Ready: 0`).
- Sau khi bật lại `tuition-consumer`, chương trình nhận đủ cả 5 mã thông báo (`d42d63d5-e604-41ba-961b-08301752cc1f`, `9d524eee-2b9b-4f5a-82cd-df1c3f68ca17`, `b02d004a-08a0-460c-8295-a6b870316c09`, `1e719042-cfd3-4707-92a6-4b1d34798b8c`, `e4015597-1939-4308-a7ee-b90c61a3dfcc`), cộng dồn học phí qua từng bước từ `1500000` lên `2500000`, `4500000`, `6000000` và chốt ở **`7000000 VND`**.
- Lệnh `docker exec rabbit rabbitmqctl list_queues name durable messages_ready messages_unacknowledged` xác nhận `tuition_queue` còn `0` message ready và `0` unacknowledged.

![RabbitMQ Management UI hiển thị tuition_queue đang giữ 5 message Ready](evidence/question-3/queue-ready-5-messages.png)

![Terminal khi bật lại tuition-consumer xử lý đủ 5 môn và xác nhận queue về 0](evidence/question-3/tuition-after-restart.png)

---

## Câu 4: Muốn thêm chương trình Thống kê sĩ số từng môn, có phải sửa chương trình Đăng ký không?

**Không cần sửa chương trình Đăng ký (`registration-service`).** Để kiểm chứng, giữ nguyên toàn bộ mã nguồn `registration-service` (kiểm tra bằng `Select-String` xác nhận không chứa bất kỳ tham chiếu nào tới `stats`), tạo module độc lập `stats-consumer` tự khai báo `@Bean Queue("stats_queue", true)` và bind trực tiếp vào cùng `FanoutExchange` `course_registration`. Khi dùng chính API của `registration-service` cũ gửi hai lượt đăng ký môn `INT001` cho `SV001` và `SV002`, cả `stats-consumer` lẫn `email-consumer` đều nhận được bản sao thông báo với cùng mã sự kiện (`47746a74-388c-4a92-95cd-71f83a4ed2ce` và `38e02efc-3bb1-49fe-818d-63edd23d235f`), giúp thống kê sĩ số môn `INT001` tăng từ `1` lên `2 sinh vien (SV001, SV002)`.

Nhờ kiến trúc Publish/Subscribe tách rời Publisher và Subscriber thông qua Fanout Exchange, `RegistrationPublisher` chỉ cần biết tên Exchange `course_registration` mà không cần biết có bao nhiêu Queue hay chương trình nào đang lắng nghe phía sau. Trong phạm vi demo này, `StatsConsumer` sử dụng `Set<String>` (`LinkedHashSet` đồng bộ hóa trong `ConcurrentHashMap`) trên RAM để đếm số `studentId` khác nhau theo từng môn trong phiên chạy, tránh đếm trùng sĩ số khi cùng một sinh viên gửi lại thông báo cho cùng một môn học thay vì chỉ đếm số lượng sự kiện thô.

### Các bước kiểm thử
1. Kiểm tra mã nguồn `registration-service` vẫn giữ nguyên và chỉ publish tới `RabbitMQConfig.EXCHANGE` (`course_registration`).
2. Khởi chạy `stats-consumer` cùng với `email-consumer` và `registration-service`.
3. Gửi hai yêu cầu đăng ký môn `INT001` (3 tín chỉ) cho `SV001` và `SV002` qua `POST http://localhost:8080/api/registrations`.
4. Quan sát output ở cả hai subscriber, kiểm tra bảng Bindings của Exchange `course_registration` trên RabbitMQ UI và dọn `stats_queue` sau khi kiểm thử.

### Kết quả thực tế
- Lệnh `Get-ChildItem registration-service\src -Recurse -Filter *.java | Select-String -Pattern 'stats'` không trả về kết quả nào.
- `stats-consumer` nhận được `47746a74-388c-4a92-95cd-71f83a4ed2ce` (`SV001` → `Mon INT001: si so 1 sinh vien (SV001)`) và `38e02efc-3bb1-49fe-818d-63edd23d235f` (`SV002` → `Mon INT001: si so 2 sinh vien (SV001, SV002)`).
- `email-consumer` cũng nhận song song cả hai thông báo với đúng hai mã UUID trên.
- Trên RabbitMQ Management UI, Exchange `course_registration` tự động có thêm binding tới `stats_queue` bên cạnh 3 queue ban đầu.

![Kiểm thử thêm stats-consumer mà không sửa registration-service ở Câu 4](evidence/question-4/stats-consumer.png)

![Binding của stats_queue tự động gắn vào Fanout Exchange course_registration trên RabbitMQ UI](evidence/question-4/new-subscriber-binding.png)

---

## Câu 5: Một thông báo bị gửi 2 lần: Học phí có bị cộng 2 lần không? Sửa thế nào?

Nếu chương trình Học phí chỉ lấy `credits * 500000` rồi cộng thẳng vào tổng mỗi khi nhận message thì khi cùng một thông báo bị gửi 2 lần, **học phí chắc chắn bị cộng 2 lần**. Ở giai đoạn tái hiện lỗi khi chạy `tuition-consumer` với profile `naive` (`app.tuition.idempotency-enabled=false` — tắt kiểm tra trùng), khi gửi cùng mã `dup-demo-001` (`SV001`, `INT001`, `3` tín chỉ) hai lần liên tiếp, tổng học phí bị tăng sai từ `1500000 VND` lên `3000000 VND`.

Để sửa lỗi, `tuition-consumer` cài đặt cơ chế **Idempotency** bằng **H2 Database ở chế độ lưu file bền vững** (`jdbc:h2:file:./data/tuition-db;AUTO_SERVER=TRUE`) kết hợp Spring Data JPA:
- Đặt `notification_id` làm **`@Id` (`PRIMARY KEY`)** trong bảng `processed_notifications`.
- Thực hiện kiểm tra tồn tại, chèn `notification_id` (`saveAndFlush`) và cộng học phí vào bảng `student_tuition` trong cùng một **`@Transactional`** của `TuitionService` trước khi `TuitionConsumer` gọi `channel.basicAck(deliveryTag, false)`.
- Nếu gặp lại `notification_id` đã tồn tại (hoặc hai luồng xử lý đồng thời vi phạm khóa chính ném `DataIntegrityViolationException`), chương trình bỏ qua không cộng học phí lần hai, in thông báo `[HOC PHI] Bo qua thong bao trung lap` và giữ nguyên tổng học phí `1500000 VND`, kể cả sau khi tắt `tuition-consumer` rồi bật lại và gửi tiếp lần thứ 3. Qua đó thấy rõ `acknowledge-mode=manual` và Manual ACK chỉ giúp bảo đảm giao nhận **at-least-once** (ít nhất một lần) chứ không tự mang lại xử lý nghiệp vụ **effectively-once** nếu thiếu cơ chế kiểm tra Idempotency ở phía Consumer.

### Các bước kiểm thử
1. **Giai đoạn tái hiện lỗi:** Xóa DB cũ, chạy `tuition-consumer` với profile `naive` (`"-Dspring-boot.run.profiles=naive"`), gửi đăng ký `{"notificationId":"dup-demo-001","studentId":"SV001","courseId":"INT001","credits":3}` hai lần liên tiếp.
2. **Giai đoạn sau khi sửa:** Xóa `./data/tuition-db` cũ, chạy `tuition-consumer` ở chế độ mặc định (bật Idempotency) và gửi `dup-demo-001` lần 1 rồi lần 2.
3. **Kiểm tra qua Restart & Database:** Dừng và khởi động lại `tuition-consumer`, sau đó gửi `dup-demo-001` lần 3 để kiểm tra khả năng chống trùng qua restart; đồng thời mở H2 Web Console (`http://localhost:8082/h2-console`) truy vấn hai bảng `PROCESSED_NOTIFICATIONS` và `STUDENT_TUITION`.

### Kết quả thực tế
- **Trước khi sửa (profile `naive`):** Cùng mã `dup-demo-001` gửi 2 lần khiến tổng học phí tăng sai từ `1500000 VND` thành `3000000 VND`.
- **Sau khi sửa (Idempotency với H2 File DB + `@Transactional`):**
  - **Lần 1 (`dup-demo-001`):** Cộng `1500000 VND`, `Tong hoc phi: 1500000 VND`.
  - **Lần 2 (`dup-demo-001`):** In `[HOC PHI] Bo qua thong bao trung lap: dup-demo-001`, `Tong hoc phi hien tai: 1500000 VND`.
  - **Sau khi tắt và bật lại `tuition-consumer`, nhận lần 3 (`dup-demo-001`):** Vẫn bỏ qua do `dup-demo-001` đã lưu bền vững trong file `./data/tuition-db.mv.db`, tổng học phí giữ nguyên `1500000 VND`.
  - **Trên H2 Console:** Bảng `PROCESSED_NOTIFICATIONS` chỉ có đúng 1 bản ghi `dup-demo-001` và bảng `STUDENT_TUITION` ghi nhận `SV001 | 1500000`.

![Giai đoạn tái hiện lỗi cộng trùng học phí trước khi bật Idempotency](evidence/question-5/naive-duplicate-bug.png)

![Giai đoạn sau khi sửa chống trùng bằng H2 Database và kiểm tra qua restart](evidence/question-5/duplicate-message.png)

![Dữ liệu thực tế hai bảng PROCESSED_NOTIFICATIONS và STUDENT_TUITION trên H2 Web Console](evidence/question-5/tuition-database.png)
