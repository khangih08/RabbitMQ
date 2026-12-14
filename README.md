# Thực hành Publisher–Subscriber với RabbitMQ & Java Spring Boot (Spring AMQP)

Dự án Maven Multi-module minh họa mô hình **Publish/Subscribe** sử dụng **RabbitMQ (Fanout Exchange)**, **Java 21**, **Spring Boot 3.4** và **H2 Database (File Mode)**.

## 1. Cấu trúc dự án

- `common`: Chứa DTO `CourseRegistrationEvent` và cấu hình Topology dùng chung `RabbitMQConfig` (`FanoutExchange`, Durable Queues, Bindings, `Jackson2JsonMessageConverter`).
- `registration-service` *(Port `8080`)*: Publisher cung cấp REST API đăng ký môn học và phát sự kiện JSON lên Fanout Exchange `course_registration`.
- `email-consumer`: Subscriber độc lập đọc `email_queue` và in thông báo gửi email xác nhận.
- `tuition-consumer` *(Port `8082` - H2 Console)*: Subscriber độc lập đọc `tuition_queue` (Manual ACK), tính học phí (`tín chỉ × 500.000 VND`), lưu bền vững vào H2 Database dạng file và chống cộng trùng bằng bảng `processed_notifications` (Idempotency).
- `schedule-consumer`: Subscriber độc lập đọc `schedule_queue` và cập nhật thời khóa biểu sinh viên trong bộ nhớ.
- `stats-consumer`: Subscriber mở rộng tự khai báo `stats_queue` và bind vào `course_registration` để thống kê sĩ số mà không cần sửa Publisher.
- `evidence/`: Thư mục lưu ảnh chụp màn hình minh chứng cho 5 câu hỏi.
- `answers.md`: Báo cáo trả lời và giải thích kiến trúc cho 5 câu hỏi thực hành.

---

## 2. Chuẩn bị môi trường & Build dự án

### Bước 1: Khởi động RabbitMQ bằng Docker

```powershell
docker run -d --name rabbit -p 5672:5672 -p 15672:15672 rabbitmq:4-management
# Hoặc nếu container đã tồn tại:
docker start rabbit
```

- RabbitMQ Management UI: http://localhost:15672 (`guest` / `guest`)

### Bước 2: Biên dịch và cài đặt các module vào local Maven repository

Sử dụng Maven Wrapper đi kèm dự án (không bắt buộc cài `mvn` toàn cục):

```powershell
.\mvnw.cmd clean install
```

*(Trên macOS/Linux dùng `./mvnw clean install`, hoặc dùng `mvn clean install` nếu đã cài Maven trong PATH).*

---

## 3. Chạy các chương trình (Mở từng Terminal riêng tại thư mục gốc)

- **Terminal 1 – Email Consumer:**
  ```powershell
  .\mvnw.cmd -pl email-consumer spring-boot:run
  ```
- **Terminal 2 – Tuition Consumer (H2 Console tại http://localhost:8082/h2-console):**
  ```powershell
  .\mvnw.cmd -pl tuition-consumer spring-boot:run
  ```
- **Terminal 3 – Schedule Consumer:**
  ```powershell
  .\mvnw.cmd -pl schedule-consumer spring-boot:run
  ```
- **Terminal 4 – Registration Service (Publisher - Port 8080):**
  ```powershell
  .\mvnw.cmd -pl registration-service spring-boot:run
  ```
- **Terminal 5 – Stats Consumer (Dùng cho Câu 4):**
  ```powershell
  .\mvnw.cmd -pl stats-consumer spring-boot:run
  ```

### Thông tin đăng nhập H2 Web Console (Tuition Consumer)
- **URL:** http://localhost:8082/h2-console
- **JDBC URL:** `jdbc:h2:file:./data/tuition-db;AUTO_SERVER=TRUE`
- **User Name:** `sa`
- **Password:** *(để trống)*

---

## 4. Lệnh kiểm thử 5 tình huống (PowerShell)

### Câu 1: Đăng ký 1 môn – cả 3 Subscriber cùng nhận bản sao sự kiện
```powershell
Invoke-RestMethod -Method Post -Uri "http://localhost:8080/api/registrations" `
  -ContentType "application/json" `
  -Body '{"notificationId":"MSG001","studentId":"SV001","courseId":"INT001","credits":3}'
```

### Câu 2: Competing Consumers – cả 3 chương trình cùng đọc `shared_queue`
1. Dừng các ứng dụng đang chạy, xóa 3 Durable Queue đã tạo từ Câu 1 trên RabbitMQ (vì Queue `durable` vẫn lưu trên Broker cho tới khi xóa) để trên UI chỉ còn duy nhất `shared_queue`:
   ```powershell
   $pair = [Convert]::ToBase64String([Text.Encoding]::ASCII.GetBytes("guest:guest"))
   "email_queue","tuition_queue","schedule_queue" | ForEach-Object {
     Invoke-RestMethod -Method Delete -Uri "http://localhost:15672/api/queues/%2F/$_" -Headers @{Authorization="Basic $pair"} -ErrorAction SilentlyContinue
   }
   ```
2. Khởi động lại 3 Consumer **và** Publisher với profile `competing` (chỉ tạo và bind `shared_queue`, không tạo 3 Queue riêng):
   ```powershell
   # Terminal 1:
   .\mvnw.cmd -pl email-consumer spring-boot:run "-Dspring-boot.run.profiles=competing"
   # Terminal 2:
   .\mvnw.cmd -pl tuition-consumer spring-boot:run "-Dspring-boot.run.profiles=competing"
   # Terminal 3:
   .\mvnw.cmd -pl schedule-consumer spring-boot:run "-Dspring-boot.run.profiles=competing"
   # Terminal 4:
   .\mvnw.cmd -pl registration-service spring-boot:run "-Dspring-boot.run.profiles=competing"
   ```
3. Gửi liên tiếp 9 message (`MSG001`..`MSG009`):
   ```powershell
   1..9 | ForEach-Object {
     $id = ("MSG{0:D3}" -f $_)
     Invoke-RestMethod -Method Post -Uri "http://localhost:8080/api/registrations" `
       -ContentType "application/json" `
       -Body "{`"notificationId`":`"$id`",`"studentId`":`"SV001`",`"courseId`":`"INT00$_`",`"credits`":3}"
   }
   ```
4. Sau khi quan sát kết quả chia tải trên 3 terminal, xóa `shared_queue` (nếu muốn UI sạch) và khởi động lại cả 4 ứng dụng ở chế độ mặc định (không có profile `competing`):
   ```powershell
   $pair = [Convert]::ToBase64String([Text.Encoding]::ASCII.GetBytes("guest:guest"))
   Invoke-RestMethod -Method Delete -Uri "http://localhost:15672/api/queues/%2F/shared_queue" -Headers @{Authorization="Basic $pair"} -ErrorAction SilentlyContinue
   ```

### Câu 3: Tắt Tuition Consumer, gửi 5 môn (14 tín chỉ = 7.000.000 VND), sau đó bật lại
1. Tắt Terminal 2 (`tuition-consumer`).*(Nếu muốn tính từ 0 VND cho `SV_Q3`, dùng mã sinh viên `SV003` hoặc xóa thư mục `tuition-consumer/data` trước khi chạy).*
2. Gửi batch 5 môn học:
   ```powershell
   Invoke-RestMethod -Method Post -Uri "http://localhost:8080/api/registrations/batch" `
     -ContentType "application/json" `
     -Body '[
       {"notificationId":"Q3_MSG01","studentId":"SV003","courseId":"INT001","credits":3},
       {"notificationId":"Q3_MSG02","studentId":"SV003","courseId":"INT002","credits":2},
       {"notificationId":"Q3_MSG03","studentId":"SV003","courseId":"INT003","credits":4},
       {"notificationId":"Q3_MSG04","studentId":"SV003","courseId":"INT004","credits":3},
       {"notificationId":"Q3_MSG05","studentId":"SV003","courseId":"INT005","credits":2}
     ]'
   ```
3. Kiểm tra http://localhost:15672/#/queues → `tuition_queue` có **5 Ready messages**.
4. Khởi động lại `tuition-consumer` → nhận đủ 5 message, tổng học phí của `SV003` đạt `7.000.000 VND`.

### Câu 4: Khởi động thêm `stats-consumer` mà không sửa `registration-service`
1. Chạy `.\mvnw.cmd -pl stats-consumer spring-boot:run` ở Terminal 5.
2. Gửi 2 lượt đăng ký cùng môn `INT001` từ `SV001` và `SV002`:
   ```powershell
   Invoke-RestMethod -Method Post -Uri "http://localhost:8080/api/registrations/batch" `
     -ContentType "application/json" `
     -Body '[
       {"notificationId":"Q4_MSG01","studentId":"SV001","courseId":"INT001","credits":3},
       {"notificationId":"Q4_MSG02","studentId":"SV002","courseId":"INT001","credits":3}
     ]'
   ```
3. Quan sát Terminal 5 hiển thị: `Mon INT001 co 2 luot dang ky.`

### Câu 5: Kiểm tra chống cộng trùng học phí (Idempotency)
Gửi 2 lần liên tiếp cùng `notificationId = "DUP_MSG001"` cho sinh viên `SV005`:
```powershell
Invoke-RestMethod -Method Post -Uri "http://localhost:8080/api/registrations" `
  -ContentType "application/json" `
  -Body '{"notificationId":"DUP_MSG001","studentId":"SV005","courseId":"INT001","credits":3}'

Invoke-RestMethod -Method Post -Uri "http://localhost:8080/api/registrations" `
  -ContentType "application/json" `
  -Body '{"notificationId":"DUP_MSG001","studentId":"SV005","courseId":"INT001","credits":3}'
```
- Lần 1 cộng `1.500.000 VND`; lần 2 báo trùng và giữ nguyên `1.500.000 VND`.
- Tắt `tuition-consumer`, bật lại và chạy lại lệnh trên lần thứ 3 → vẫn phát hiện trùng từ H2 file DB và giữ nguyên `1.500.000 VND`.

