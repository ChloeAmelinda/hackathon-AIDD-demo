# PHIẾU NỘP BÀI – HACKATHON 01 (150 PHÚT)

- **Mã đề:** 01
- **Họ và tên:** Vũ Thu Trang
- **Lớp:** HN-KS24-CNTT4
- **Link repository GitHub:** https://github.com/ChloeAmelinda/hackathon-AIDD-demo.git
- **Hệ điều hành:** Windows
- **Phiên bản Java, Gradle, Node:** Java OpenJDK 17.0.20 (Temurin) | Gradle 8.14.3 | Node.js v22.18.0 (npm 11.5.2) | MySQL 8.0

---

## 1. Tóm tắt quy trình AI-Driven & Tài liệu trong repository
Liệt kê đường dẫn các tệp quy ước, phân tích/đặc tả và kế hoạch bạn đã tạo trong repository:

```text
Quy trình AI-Driven áp dụng: Phân tích & chốt đặc tả -> Lập kế hoạch theo giai đoạn -> Triển khai từng phần -> Rà soát độc lập & kiểm chứng chạy thực tế.
1. Quy ước & rào chắn kỹ thuật cho AI (AI Guardrails & Rules):
   - AGENTS.md: Thiết lập các ràng buộc bắt buộc và kiểm chứng được (tuyệt đối không đọc/in/commit .env, giữ nguyên sample-agent.diff, đặt tên tiếng Anh thống nhất, dùng SystemDateProvider với mốc cố định PAWCARE_TODAY=2026-12-20, parse ngày chặt chẽ bằng ResolverStyle.STRICT, chuẩn hoá lỗi JSON {"error":"..."}, chặn ép kiểu số thực sang nguyên, áp dụng @Transactional + khoá PESSIMISTIC_WRITE, kỷ luật Git & bằng chứng chạy thật).
2. Tài liệu đặc tả nghiệp vụ, API Contract & trường hợp biên:
   - docs/spec.md: Mô tả đầy đủ Vấn đề 1–3, thiết kế mở rộng schema MySQL (bảng stays + reschedule_logs tương thích ngược với init.sql gốc), chi tiết từng endpoint/status code, bảng ma trận 19 ca biên và danh sách phạm vi loại trừ (Out of Scope).
3. Kế hoạch triển khai & tiêu chí nghiệm thu theo giai đoạn:
   - docs/plan.md: Chia lộ trình 6 giai đoạn (Phase 0 -> Phase 5) theo thứ tự phụ thuộc từ baseline, database, backend, frontend đến kiểm thử/rà soát bảo mật và hoàn thiện nộp bài, kèm cổng nghiệm thu cụ thể.
4. Kiểm thử tự động & rà soát bảo mật độc lập:
   - 92/92 test JUnit 5 + Mockito + @WebMvcTest (MockMvc) đạt qua `gradle test --rerun-tasks`.
   - Rà soát độc lập về bảo mật & đồng thời (khoá PESSIMISTIC_WRITE chống vượt sức chứa, chuẩn hoá GlobalExceptionHandler cho 404/405/415, escape ký tự wildcard trong truy vấn LIKE).
```

---

## 2. Bằng chứng chạy thật – Vấn đề 1 (Quản lý đơn cốt lõi: Danh sách, Lọc, Tạo đơn, Huỷ đơn)
Dán đầu vào và kết quả chạy thực tế (cả ca thành công lẫn ca lỗi biên như tìm `" milo "`, trạng thái sai, đầy 4 chuồng, huỷ đơn đã huỷ):

```text
Môi trường chạy thật: MySQL 8.0 (pawcare_db nạp từ database/init.sql, 9 đơn mẫu), Spring Boot 3.3.5 cổng 8080 với PAWCARE_TODAY=2026-12-20.

>>> [Health] GET http://localhost:8080/api/health
    HTTP 200: {"today":"2026-12-20","ok":true}

>>> [P1.1 Danh sách toàn bộ - sắp xếp id ASC (9 đơn mẫu)] GET http://localhost:8080/api/stays
    HTTP 200: [{"id":1,"petName":"Milo","ownerName":"Nguyen Minh Anh","kennelType":"SMALL","checkInDate":"2026-12-25","nights":2,"totalPrice":400000,"status":"BOOKED","rescheduleCount":0,"totalFee":0,"loyaltyCode":null,"discount":0,"finalAmount":null},{"id":2,"petName":"Bong","ownerName":"Tran Quoc Bao","kennelType":"SMALL","checkInDate":"2026-12-22","nights":3,"totalPrice":600000,"status":"BOOKED","rescheduleCount":0,"totalFee":0,"loyaltyCode":null,"discount":0,"finalAmount":null},{"id":3,"petName":"Lucky","ownerName":"Le Thu Ha","kennelType":"LARGE","checkInDate":"2026-12-20","nights":2,"totalPrice":500000,"status":"BOOKED","rescheduleCount":0,"totalFee":0,"loyaltyCode":null,"discount":0,"finalAmount":null},{"id":4,"petName":"Kiki","ownerName":"Pham Gia Huy","kennelType":"SMALL","checkInDate":"2026-12-28","nights":1,"totalPrice":200000,"status":"CANCELLED","rescheduleCount":0,"totalFee":0,"loyaltyCode":null,"discount":0,"finalAmount":null},{"id":5,"petName":"Max","ownerName":"Do Hai Nam","kennelType":"LARGE","checkInDate":"2026-12-15","nights":2,"totalPrice":500000,"status":"COMPLETED","rescheduleCount":0,"totalFee":0,"loyaltyCode":null,"discount":0,"finalAmount":500000},{"id":6,"petName":"Su","ownerName":"Vo Lan Chi","kennelType":"SMALL","checkInDate":"2026-12-26","nights":1,"totalPrice":200000,"status":"BOOKED","rescheduleCount":0,"totalFee":0,"loyaltyCode":null,"discount":0,"finalAmount":null},{"id":7,"petName":"Bi","ownerName":"Hoang Duc Anh","kennelType":"SMALL","checkInDate":"2026-12-26","nights":1,"totalPrice":200000,"status":"BOOKED","rescheduleCount":0,"totalFee":0,"loyaltyCode":null,"discount":0,"finalAmount":null},{"id":8,"petName":"Na","ownerName":"Bui Thanh Mai","kennelType":"SMALL","checkInDate":"2026-12-26","nights":1,"totalPrice":200000,"status":"BOOKED","rescheduleCount":0,"totalFee":0,"loyaltyCode":null,"discount":0,"finalAmount":null},{"id":9,"petName":"Xoai","ownerName":"Dang Quang Vinh","kennelType":"SMALL","checkInDate":"2026-12-26","nights":1,"totalPrice":200000,"status":"BOOKED","rescheduleCount":0,"totalFee":0,"loyaltyCode":null,"discount":0,"finalAmount":null}]

>>> [P1.2 Lọc petName=" milo " (trim + không phân biệt hoa thường)] GET http://localhost:8080/api/stays?petName=%20milo%20
    HTTP 200: [{"id":1,"petName":"Milo","ownerName":"Nguyen Minh Anh","kennelType":"SMALL","checkInDate":"2026-12-25","nights":2,"totalPrice":400000,"status":"BOOKED","rescheduleCount":0,"totalFee":0,"loyaltyCode":null,"discount":0,"finalAmount":null}]

>>> [P1.3 Lọc status=BOOKED] GET http://localhost:8080/api/stays?status=BOOKED
    HTTP 200: (trả về 7 đơn BOOKED: #1, #2, #3, #6, #7, #8, #9)

>>> [P1.4 Trạng thái sai -> 400] GET http://localhost:8080/api/stays?status=INVALID
    HTTP 400: {"error":"Invalid status: must be BOOKED, CANCELLED, or COMPLETED"}

>>> [P1.5 Tạo đơn hợp lệ SMALL (2 đêm -> 400000) -> 201] POST http://localhost:8080/api/stays
    Body: {"petName":"Coco","ownerName":"Le Minh","kennelType":"SMALL","checkInDate":"2026-12-24","nights":2}
    HTTP 201: {"id":10,"petName":"Coco","ownerName":"Le Minh","kennelType":"SMALL","checkInDate":"2026-12-24","nights":2,"totalPrice":400000,"status":"BOOKED","rescheduleCount":0,"totalFee":0,"loyaltyCode":null,"discount":0,"finalAmount":null}

>>> [P1.6 Ngày lịch không tồn tại 2026-02-31 -> 400] POST http://localhost:8080/api/stays
    Body: {"petName":"Test","ownerName":"Owner","kennelType":"SMALL","checkInDate":"2026-02-31","nights":2}
    HTTP 400: {"error":"checkInDate must be a valid calendar date (YYYY-MM-DD)"}

>>> [P1.7 Ngày nhận trước TODAY (2026-12-19) -> 400] POST http://localhost:8080/api/stays
    Body: {"petName":"Test","ownerName":"Owner","kennelType":"SMALL","checkInDate":"2026-12-19","nights":2}
    HTTP 400: {"error":"checkInDate cannot be earlier than 2026-12-20"}

>>> [P1.8 Số đêm vượt 30 -> 400] POST http://localhost:8080/api/stays
    Body: {"petName":"Test","ownerName":"Owner","kennelType":"SMALL","checkInDate":"2026-12-24","nights":31}
    HTTP 400: {"error":"nights must be an integer between 1 and 30"}

>>> [P1.9 Số đêm thập phân 2.5 -> 400] POST http://localhost:8080/api/stays
    Body: {"petName":"Test","ownerName":"Owner","kennelType":"SMALL","checkInDate":"2026-12-24","nights":2.5}
    HTTP 400: {"error":"Invalid request body or field type"}

>>> [P1.10 Đầy 4 chuồng SMALL ngày 2026-12-26 -> 409] POST http://localhost:8080/api/stays
    Body: {"petName":"FullPet","ownerName":"Owner","kennelType":"SMALL","checkInDate":"2026-12-26","nights":1}
    HTTP 409: {"error":"SMALL kennel capacity is full for 2026-12-26"}

>>> [P1.11 Huỷ đơn BOOKED #10 (giữ dòng DB, chuyển CANCELLED) -> 200] POST http://localhost:8080/api/stays/10/cancel
    HTTP 200: {"id":10,"petName":"Coco","ownerName":"Le Minh","kennelType":"SMALL","checkInDate":"2026-12-24","nights":2,"totalPrice":400000,"status":"CANCELLED","rescheduleCount":0,"totalFee":0,"loyaltyCode":null,"discount":0,"finalAmount":null}

>>> [P1.12 Huỷ đơn đã CANCELLED #4 -> 409] POST http://localhost:8080/api/stays/4/cancel
    HTTP 409: {"error":"Only BOOKED stays can be cancelled"}

>>> [P1.13 Huỷ đơn đã COMPLETED #5 -> 409] POST http://localhost:8080/api/stays/5/cancel
    HTTP 409: {"error":"Only BOOKED stays can be cancelled"}

>>> [P1.14 Huỷ đơn không tồn tại #999 -> 404] POST http://localhost:8080/api/stays/999/cancel
    HTTP 404: {"error":"Stay not found: 999"}
```

---

## 3. Bằng chứng chạy thật – Vấn đề 2 (Đổi ngày nhận chuồng & Lịch sử đổi lịch)
Dán đầu vào và kết quả chạy thực tế (phí 0%, phí 15%, phí 30%, chặn lần 3, chặn đầy 4 chỗ cùng loại, lịch sử đổi):

```text
>>> [P2.1 Đổi #1 Milo (2026-12-25 -> 2026-12-29, báo trước 5 ngày >= 3 -> phí 0%)] POST http://localhost:8080/api/stays/1/reschedule
    Body: {"newDate":"2026-12-29"}
    HTTP 200: {"stay":{"id":1,"petName":"Milo","ownerName":"Nguyen Minh Anh","kennelType":"SMALL","checkInDate":"2026-12-29","nights":2,"totalPrice":400000,"status":"BOOKED","rescheduleCount":1,"totalFee":0,"loyaltyCode":null,"discount":0,"finalAmount":null},"fee":0,"history":[{"id":1,"stayId":1,"oldDate":"2026-12-25","newDate":"2026-12-29","daysBefore":5,"fee":0,"rescheduledAt":"2026-12-20"}]}

>>> [P2.2 Đổi #2 Bong (2026-12-22 -> 2026-12-29, báo trước 2 ngày -> phí 15% = 90000)] POST http://localhost:8080/api/stays/2/reschedule
    Body: {"newDate":"2026-12-29"}
    HTTP 200: {"stay":{"id":2,"petName":"Bong","ownerName":"Tran Quoc Bao","kennelType":"SMALL","checkInDate":"2026-12-29","nights":3,"totalPrice":600000,"status":"BOOKED","rescheduleCount":1,"totalFee":90000,"loyaltyCode":null,"discount":0,"finalAmount":null},"fee":90000,"history":[{"id":2,"stayId":2,"oldDate":"2026-12-22","newDate":"2026-12-29","daysBefore":2,"fee":90000,"rescheduledAt":"2026-12-20"}]}

>>> [P2.3 Đổi #3 Lucky LARGE (2026-12-20 -> 2026-12-26, báo trước 0 ngày -> phí 30% = 150000; tách sức chứa LARGE còn trống dù SMALL đầy 4/4)] POST http://localhost:8080/api/stays/3/reschedule
    Body: {"newDate":"2026-12-26"}
    HTTP 200: {"stay":{"id":3,"petName":"Lucky","ownerName":"Le Thu Ha","kennelType":"LARGE","checkInDate":"2026-12-26","nights":2,"totalPrice":500000,"status":"BOOKED","rescheduleCount":1,"totalFee":150000,"loyaltyCode":null,"discount":0,"finalAmount":null},"fee":150000,"history":[{"id":3,"stayId":3,"oldDate":"2026-12-20","newDate":"2026-12-26","daysBefore":0,"fee":150000,"rescheduledAt":"2026-12-20"}]}

>>> [P2.4 Đổi #1 Milo lần 2 (2026-12-29 -> 2026-12-30) -> 200] POST http://localhost:8080/api/stays/1/reschedule
    Body: {"newDate":"2026-12-30"}
    HTTP 200: {"stay":{"id":1,"petName":"Milo","ownerName":"Nguyen Minh Anh","kennelType":"SMALL","checkInDate":"2026-12-30","nights":2,"totalPrice":400000,"status":"BOOKED","rescheduleCount":2,"totalFee":0,"loyaltyCode":null,"discount":0,"finalAmount":null},"fee":0,"history":[{"id":1,"stayId":1,"oldDate":"2026-12-25","newDate":"2026-12-29","daysBefore":5,"fee":0,"rescheduledAt":"2026-12-20"},{"id":4,"stayId":1,"oldDate":"2026-12-29","newDate":"2026-12-30","daysBefore":9,"fee":0,"rescheduledAt":"2026-12-20"}]}

>>> [P2.5 Chặn đổi lần 3 #1 Milo -> 409] POST http://localhost:8080/api/stays/1/reschedule
    Body: {"newDate":"2026-12-31"}
    HTTP 409: {"error":"Stay has reached the maximum of 2 reschedules"}

>>> [P2.6 Chặn #2 Bong (SMALL) đổi vào ngày 2026-12-26 đã đầy 4 SMALL -> 409] POST http://localhost:8080/api/stays/2/reschedule
    Body: {"newDate":"2026-12-26"}
    HTTP 409: {"error":"SMALL kennel capacity is full for 2026-12-26"}

>>> [P2.7 Đổi trùng ngày hiện tại -> 400] POST http://localhost:8080/api/stays/2/reschedule
    Body: {"newDate":"2026-12-29"}
    HTTP 400: {"error":"newDate must be different from current checkInDate"}

>>> [P2.8 Đổi sang ngày quá khứ (< TODAY) -> 400] POST http://localhost:8080/api/stays/2/reschedule
    Body: {"newDate":"2026-12-19"}
    HTTP 400: {"error":"newDate cannot be earlier than 2026-12-20"}

>>> [P2.9 Đổi sang ngày lịch không hợp lệ -> 400] POST http://localhost:8080/api/stays/2/reschedule
    Body: {"newDate":"2026-02-31"}
    HTTP 400: {"error":"newDate must be a valid calendar date (YYYY-MM-DD)"}

>>> [P2.10 Đổi đơn đã CANCELLED #4 -> 409] POST http://localhost:8080/api/stays/4/reschedule
    Body: {"newDate":"2026-12-30"}
    HTTP 409: {"error":"Only BOOKED stays can be rescheduled"}

>>> [P2.11 Lịch sử đổi lịch bền vững từ MySQL của #1 Milo] GET http://localhost:8080/api/stays/1/reschedule-logs
    HTTP 200: [{"id":1,"stayId":1,"oldDate":"2026-12-25","newDate":"2026-12-29","daysBefore":5,"fee":0,"rescheduledAt":"2026-12-20"},{"id":4,"stayId":1,"oldDate":"2026-12-29","newDate":"2026-12-30","daysBefore":9,"fee":0,"rescheduledAt":"2026-12-20"}]

>>> [P2.12 Lịch sử đổi lịch bền vững từ MySQL của #2 Bong] GET http://localhost:8080/api/stays/2/reschedule-logs
    HTTP 200: [{"id":2,"stayId":2,"oldDate":"2026-12-22","newDate":"2026-12-29","daysBefore":2,"fee":90000,"rescheduledAt":"2026-12-20"}]
```

---

## 4. Bằng chứng chạy thật – Vấn đề 3 (Hoàn tất đơn với PAW10 & Báo cáo theo ngày)
Dán đầu vào và kết quả chạy thực tế (hoàn tất đơn #2 có PAW10, từ chối mã sai/đơn 1 đêm, báo cáo ngày 2026-12-29 & 2026-12-26):

```text
>>> [P3.1 Hoàn tất đơn #2 Bong (3 đêm, totalPrice=600000, totalFee=90000) với PAW10 -> discount=60000, finalAmount=630000] POST http://localhost:8080/api/stays/2/complete
    Body: {"loyaltyCode":"PAW10"}
    HTTP 200: {"id":2,"petName":"Bong","ownerName":"Tran Quoc Bao","kennelType":"SMALL","checkInDate":"2026-12-29","nights":3,"totalPrice":600000,"status":"COMPLETED","rescheduleCount":1,"totalFee":90000,"loyaltyCode":"PAW10","discount":60000,"finalAmount":630000}

>>> [P3.2 Từ chối PAW10 cho đơn 1 đêm (#6 Su) -> 400] POST http://localhost:8080/api/stays/6/complete
    Body: {"loyaltyCode":"PAW10"}
    HTTP 400: {"error":"Loyalty code PAW10 requires at least 2 nights"}

>>> [P3.3 Từ chối mã ưu đãi sai -> 400] POST http://localhost:8080/api/stays/6/complete
    Body: {"loyaltyCode":"INVALID"}
    HTTP 400: {"error":"Invalid loyaltyCode"}

>>> [P3.4 Chặn huỷ đơn sau khi đã COMPLETED #2 -> 409] POST http://localhost:8080/api/stays/2/cancel
    HTTP 409: {"error":"Only BOOKED stays can be cancelled"}

>>> [P3.5 Chặn đổi lịch sau khi đã COMPLETED #2 -> 409] POST http://localhost:8080/api/stays/2/reschedule
    Body: {"newDate":"2026-12-30"}
    HTTP 409: {"error":"Only BOOKED stays can be rescheduled"}

>>> [P3.6 Báo cáo ngày 2026-12-29 (có đơn #2 Bong COMPLETED)] GET http://localhost:8080/api/reports/daily?date=2026-12-29
    HTTP 200: {"date":"2026-12-29","capacity":{"small":{"used":0,"available":4,"total":4},"large":{"used":0,"available":4,"total":4}},"completedCount":1,"totalBasePrice":600000,"totalRescheduleFee":90000,"totalDiscount":60000,"totalFinalAmount":630000}

>>> [P3.7 Báo cáo ngày 2026-12-26 (4 SMALL BOOKED + 1 LARGE BOOKED từ #3 Lucky, 0 COMPLETED)] GET http://localhost:8080/api/reports/daily?date=2026-12-26
    HTTP 200: {"date":"2026-12-26","capacity":{"small":{"used":4,"available":0,"total":4},"large":{"used":1,"available":3,"total":4}},"completedCount":0,"totalBasePrice":0,"totalRescheduleFee":0,"totalDiscount":0,"totalFinalAmount":0}

>>> [P3.8 Báo cáo ngày 2026-12-15 (đơn mẫu #5 Max COMPLETED)] GET http://localhost:8080/api/reports/daily?date=2026-12-15
    HTTP 200: {"date":"2026-12-15","capacity":{"small":{"used":0,"available":4,"total":4},"large":{"used":0,"available":4,"total":4}},"completedCount":1,"totalBasePrice":500000,"totalRescheduleFee":0,"totalDiscount":0,"totalFinalAmount":500000}

>>> [P3.9 Báo cáo ngày thiếu tham số date -> 400] GET http://localhost:8080/api/reports/daily
    HTTP 400: {"error":"date is required and must use YYYY-MM-DD format"}

>>> [P3.10 Báo cáo ngày sai định dạng lịch 2026-02-31 -> 400] GET http://localhost:8080/api/reports/daily?date=2026-02-31
    HTTP 400: {"error":"date must be a valid calendar date (YYYY-MM-DD)"}
```

---

## 5. Phản biện mã agent – Vấn đề 4 (`sample-agent.diff`)

| STT | Vị trí / Đoạn mã lỗi | Hậu quả khi chạy thực tế | Cách sửa đúng |
|---|---|---|---|
| 1 | `StayService.java` — phương thức `cancelStay` (**dòng 9–11** trong `sample-agent.diff`): Agent đã **xoá mất** chốt kiểm tra trạng thái `- if (stay.getStatus() != StayStatus.BOOKED) { throw new ApiException(HttpStatus.CONFLICT, "Only BOOKED stays can be cancelled"); }`. | Gây lỗi hồi quy (regression) nghiêm trọng: các đơn đã `COMPLETED` (như đơn #5 `Max` đã thanh toán) hoặc đã `CANCELLED` (như đơn #4 `Kiki`) vẫn bị ghi đè sang `CANCELLED` và trả về `200 OK` thay vì `409 Conflict`. Hệ quả là sai lệch doanh thu báo cáo ngày và phá vỡ tính bất biến của vòng đời đơn. | Giữ nguyên bước kiểm tra `if (stay.getStatus() != StayStatus.BOOKED)` và ném `ApiException(HttpStatus.CONFLICT, "Only BOOKED stays can be cancelled")` trước khi cập nhật `stay.setStatus(StayStatus.CANCELLED)`. |
| 2 | `StayService.java` — phương thức `rescheduleStay` (**dòng 27–30** trong `sample-agent.diff`): `long usedCapacity = stayRepository.countByCheckInDateAndStatus(newDate, StayStatus.BOOKED);`. | Cộng dồn số đơn `BOOKED` của cả chuồng `SMALL` và `LARGE` thay vì tách theo từng loại chuồng. Khi ngày `2026-12-26` đã đầy `4/4` chuồng `SMALL` nhưng `LARGE` vẫn trống `0/4`, đơn `LARGE` (#3 `Lucky`) bị từ chối oan với lỗi `409`; tương tự, một ngày có `2 SMALL + 2 LARGE` sẽ bị báo đầy cho cả hai loại. | Đếm sức chứa riêng theo loại chuồng của đơn đang đổi lịch: `stayRepository.countByCheckInDateAndKennelTypeAndStatus(newDate, stay.getKennelType(), StayStatus.BOOKED)`. |
| 3 | `StayService.java` — phương thức `rescheduleStay` (**dòng 32–35** trong `sample-agent.diff`): `long daysBefore = ChronoUnit.DAYS.between(stay.getCheckInDate(), newDate);` *(đồng thời bỏ qua kiểm tra `daysBefore < 0`)*. | Tính sai bản chất số ngày báo trước vì đo khoảng cách giữa ngày cũ và ngày mới thay vì từ `TODAY` (`PAWCARE_TODAY`) đến ngày nhận chuồng cũ. Cụ thể: đơn #3 `Lucky` (check-in đúng `2026-12-20` = `TODAY`, phải chịu phí **30% = 150.000đ**) khi dời sang `2026-12-25` bị tính `daysBefore = 5` → **0đ (thất thoát doanh thu)**; ngược lại đơn #1 `Milo` (`2026-12-25`, cách `TODAY` 5 ngày, lẽ ra **0đ**) dời sang `2026-12-26` bị tính `daysBefore = 1` → **thu oan phí 15% = 60.000đ**. Ngoài ra, đơn quá hạn (`checkInDate < TODAY`) cũng không bị chặn `409`. *(Ghi chú thêm: dòng 17–37 thiếu kiểm tra `newDate < TODAY` và `newDate.equals(oldDate)` → `400`; dòng 40–41 không ghi lịch sử vào `reschedule_logs` mà trả cứng `List.of()`.)* | Lấy mốc ngày hệ thống qua `LocalDate today = systemDateProvider.getToday();` và tính `long daysBefore = ChronoUnit.DAYS.between(today, stay.getCheckInDate());`. Chặn `409 Conflict` nếu `daysBefore < 0`; bổ sung validate `newDate.isBefore(today)` và `newDate.equals(oldDate)` → `400`; tính phí đúng biểu mức theo `daysBefore` (`0` → 30%, `1–2` → 15%, `>= 3` → 0%); bọc trong `@Transactional`, lưu bản ghi `RescheduleLog` vào MySQL và trả lịch sử thực từ `rescheduleLogRepository`. |

---

## 6. Rà soát thay đổi, Build React & Lịch sử Git
Dán kết quả `git log --oneline`, `git diff --stat` (hoặc `git log --stat -n 3`), `git status` và kết quả `npm run build` ở `frontend/`:

```text
=== git log --oneline ===
6a4f797 fix(backend): use ANSI-safe ESCAPE '!' in petName LIKE query for Hibernate 6 and MySQL 8
f7b339f test(backend): add 92 unit/MockMvc tests and apply security/concurrency hardening
afcfdbf feat(frontend): integrate React UI for stays, reschedule history, complete, and daily report
07c37bc feat(backend): implement stays, reschedule, complete, and daily report APIs with MySQL schema
a96b742 docs: add AI project conventions, specification, and implementation plan
8d30441 chore: initial starter-kit baseline

=== git diff --stat 8d30441..HEAD ===
 AGENTS.md                                          |  40 ++
 docs/plan.md                                       |  34 +
 docs/spec.md                                       | 122 ++++
 .../java/com/pawcare/config/JacksonConfig.java     |  15 +
 .../com/pawcare/controller/HealthController.java   |  10 +-
 .../com/pawcare/controller/ReportController.java   |  25 +
 .../com/pawcare/controller/StayController.java     |  78 +++
 .../com/pawcare/dto/CapacitySummaryResponse.java   |   4 +
 .../com/pawcare/dto/CompleteStayRequest.java       |   3 +
 .../com/pawcare/dto/CreateStayRequest.java         |   8 +
 .../com/pawcare/dto/DailyReportResponse.java       |  10 +
 .../com/pawcare/dto/KennelCapacityResponse.java    |   3 +
 .../com/pawcare/dto/RescheduleLogResponse.java     |  24 +
 .../com/pawcare/dto/RescheduleRequest.java         |   3 +
 .../com/pawcare/dto/RescheduleResponse.java        |   6 +
 .../main/java/com/pawcare/dto/StayResponse.java    |  46 ++
 .../main/java/com/pawcare/entity/KennelType.java   |  16 +
 .../java/com/pawcare/entity/RescheduleLog.java     | 113 +++
 .../src/main/java/com/pawcare/entity/Stay.java     | 164 +++++
 .../main/java/com/pawcare/entity/StayStatus.java   |   7 +
 .../com/pawcare/exception/ApiException.java        |  16 +
 .../pawcare/exception/GlobalExceptionHandler.java  |  82 +++
 .../repository/RescheduleLogRepository.java        |   9 +
 .../com/pawcare/repository/StayRepository.java     |  32 +
 .../java/com/pawcare/service/ReportService.java    |  81 +++
 .../main/java/com/pawcare/service/StayService.java | 303 +++++++++
 .../com/pawcare/service/SystemDateProvider.java    |  23 +
 .../com/pawcare/util/StrictDateParser.java         |  29 +
 .../StayAndReportControllerWebMvcTest.java         | 321 +++++++++
 .../com/pawcare/service/ReportServiceTest.java     | 156 +++++
 .../com/pawcare/service/StayServiceTest.java       | 756 ++++++++++++++++++++
 .../com/pawcare/util/StrictDateParserTest.java     |  64 ++
 pawcare-clinic/database/init.sql                   |  25 +-
 pawcare-clinic/frontend/src/App.jsx                | 643 +++++++++++++----
 pawcare-clinic/frontend/src/api/pawcareApi.js      | 109 +++
 .../frontend/src/components/CompleteModal.jsx      | 147 ++++
 .../frontend/src/components/DailyReportCard.jsx    | 134 ++++
 .../frontend/src/components/HistoryModal.jsx       | 152 +++++
 .../frontend/src/components/RescheduleModal.jsx    | 202 ++++++
 pawcare-clinic/frontend/src/styles.css             | 757 ++++++++++++++++++++-
 pawcare-clinic/frontend/src/utils/format.js        |  31 +
 41 files changed, 4662 insertions(+), 141 deletions(-)
(Không sửa sample-agent.diff, không sửa build.gradle/package.json, không commit .env/build/node_modules/dist)

=== Kiểm thử Backend (Gradle 8.14.3) ===
gradle test --rerun-tasks -> BUILD SUCCESSFUL (92/92 tests PASSED, 0 failed)

=== npm run build (pawcare-clinic/frontend) ===
> pawcare-frontend@1.0.0 build
> vite build

vite v5.4.21 building for production...
✓ 37 modules transformed.
dist/index.html                   0.42 kB │ gzip:  0.28 kB
dist/assets/index-D1iHP9Hb.css    8.88 kB │ gzip:  2.39 kB
dist/assets/index-inqEfIoh.js   168.02 kB │ gzip: 52.71 kB
✓ built in 4.66s

=== Kiểm tra Vite proxy -> Backend ===
GET http://localhost:5173/api/health -> {"today":"2026-12-20","ok":true}

=== git status ===
On branch main
nothing to commit, working tree clean
```
