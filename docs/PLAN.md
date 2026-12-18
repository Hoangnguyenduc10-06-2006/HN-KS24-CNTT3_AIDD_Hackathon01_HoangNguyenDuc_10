# Kế hoạch triển khai theo từng bước — HomeNest Booking

Mỗi bước triển khai gồm đầy đủ Backend + MySQL (nếu có) + Frontend React, kết thúc bằng bước kiểm chứng chạy thật và 1 commit độc lập.

---

## Bước 0: Khởi tạo kho mã và tài liệu chuẩn bị
- **Công việc:**
  1. Khởi tạo Git, tạo commit đầu tiên là `starter-kit` nguyên bản (xác nhận `.env`, `build/`, `.gradle/`, `node_modules/` bị ignore).
  2. Viết `AGENTS.md`, `docs/SPEC.md` (có đủ trường hợp biên, phạm vi không làm và quy tắc tự quyết mục 4.3), `docs/PLAN.md`.
- **Cách kiểm chứng:**
  - `git log --oneline` có commit #1 là starter-kit gốc.
  - `git status --ignored --short` xác nhận `.env` và thư mục build không bị theo dõi.

## Bước 1 (Mục 4.1): Sửa lỗi lọc theo ngày, lọc `minNights` và nhận phòng
- **Backend:**
  - Sửa bộ lọc `date` trong `BookingService.listBookings` từ `checkInDate < D < checkOutDate` thành `checkInDate <= D < checkOutDate`.
  - Thêm tham số `minNights` vào `BookingController.listBookings` và `BookingService.listBookings` (chỉ nhận số nguyên dương `>= 1`, sai trả `400`, kết hợp AND với `status` và `date`).
  - Thêm `POST /api/bookings/{id}/check-in` kiểm tra tồn tại (`404`), trạng thái `BOOKED` (`409`), khoảng ngày `checkInDate <= TODAY < checkOutDate` (`409`).
- **Frontend:**
  - Cập nhật `bookingsApi.js` truyền `minNights` và thêm hàm `checkInBooking(id)`.
  - Thêm ô nhập `Số đêm tối thiểu`, cột `Số đêm`, và nút `Nhận phòng` trên giao diện.
- **Cách kiểm chứng:**
  - Unit/integration tests với Gradle (`.\gradlew.bat test`).
  - Chạy thật với `init.sql`:
    - `GET /api/bookings?date=2026-12-18` trả `#1`, `#3`, `#14` (không có `#4`).
    - `GET /api/bookings?minNights=3&status=BOOKED` trả `#6`, `#12`, `#20`.
    - `GET /api/bookings?minNights=0`, `minNights=2.5`, `minNights=abc` → `400`.
    - `POST /api/bookings/1/check-in` và `POST /api/bookings/14/check-in` → `200` (`CHECKED_IN`).
    - `POST /api/bookings/2/check-in` (chưa tới ngày) → `409`; `POST /api/bookings/3/check-in` (sai trạng thái) → `409`; `POST /api/bookings/999/check-in` → `404`.
  - `npm run build` ở `frontend/` không lỗi.

## Bước 2 (Mục 4.2): Đổi ngày nhận phòng có tính phí và lưu lịch sử MySQL
- **MySQL / JPA:**
  - Tạo entity `DateChangeHistory` ánh xạ bảng `date_change_histories` (`id`, `booking_id`, `old_check_in_date`, `new_check_in_date`, `notice_days`, `fee`, `changed_date`) và `DateChangeHistoryRepository`.
- **Backend:**
  - Thêm `ChangeDateRequest` DTO.
  - Thêm `POST /api/bookings/{id}/change-date` (`@Transactional`), `GET /api/bookings/{id}`, `GET /api/bookings/{id}/history`.
  - Áp dụng đúng công thức `noticeDays = ChronoUnit.DAYS.between(today, oldCheckInDate)`, phí `0% / 10% / 25%` (`HALF_UP`), cộng `changeFee` đúng 1 lần, kiểm tra trùng phòng chỉ trên `BOOKED` và `CHECKED_IN` (bỏ qua chính nó).
- **Frontend:**
  - Thêm API `changeBookingDate(id, newCheckInDate)` và `fetchBookingDetail(id)`.
  - Thêm nút `Đổi ngày` (mở form đổi ngày) và nút `Lịch sử` (mở bảng lịch sử đọc từ MySQL).
- **Cách kiểm chứng:**
  - Unit/integration tests với Gradle.
  - Chạy thật trên `init.sql`:
    - Báo trước >= 7 ngày (`#5`, phí `0`), 3–6 ngày (`#6`, phí `165000`), 0–2 ngày (`#7` hoặc `#12`, phí `25%`).
    - Trùng phòng active (`#7` sang `2026-12-23` trùng `#8`) → `409`; sát ngày trả phòng (`#7` sang `2026-12-22` trả `12-24` sát `#8`) → `200`; trùng đơn `CANCELLED` (`#1` sang `2026-12-22` trùng `#11` đã huỷ) → `200`.
    - Quá 2 lần (`#9`) → `409`; đã qua ngày nhận (`#14`) → `409`; sai trạng thái (`#3`, `#11`) → `409`; ngày sai/trước TODAY/trùng ngày cũ → `400`; không tồn tại → `404`.
    - Kiểm tra trực tiếp bảng `date_change_histories` trong MySQL và tải lại trang React vẫn còn lịch sử.

## Bước 3 (Mục 4.3): Huỷ đặt phòng, đổi phòng cùng hạng (tự quyết) và báo cáo theo ngày
- **Backend:**
  - Thêm `POST /api/bookings/{id}/cancel` (phạt 0/1/2 đêm, không quá số đêm ở, hoàn `roomCharge - cancelFee`, không hoàn `changeFee`, lưu `cancelledDate = TODAY`).
  - Thêm `ChangeRoomRequest` DTO và `POST /api/bookings/{id}/change-room` đúng quy tắc tự quyết trong `docs/SPEC.md` mục 4.2.
  - Thêm `DailyReportResponse` DTO, `ReportController` và `GET /api/reports/daily?date=YYYY-MM-DD`.
- **Frontend:**
  - Thêm `cancelBooking(id)`, `changeBookingRoom(id, newRoomId)`, `fetchDailyReport(date)`.
  - Thêm nút `Huỷ đơn`, nút `Đổi phòng`, cột `Phí huỷ / Hoàn` và thẻ **Báo cáo theo ngày**.
- **Cách kiểm chứng:**
  - Unit/integration tests với Gradle.
  - Chạy thật trên `init.sql`:
    - Huỷ báo trước >= 7 ngày (`#5`: phạt `0`, hoàn `1.000.000`), 3–6 ngày (`#6`: phạt `550.000`, hoàn `1.100.000`), 0–2 ngày (`#12`: phạt `1.000.000`, hoàn `500.000`), đơn 1 đêm (`#13`: phạt `850.000`, hoàn `0`).
    - Huỷ sai trạng thái / đã qua ngày nhận (`#3`, `#14`) → `409`; không tồn tại → `404`; đổi ngày / nhận phòng sau khi huỷ → `409`.
    - Đổi phòng cùng hạng (`#3` → Room 203 thành công, giữ nguyên giá & `changeCount = 0`; khác hạng → `409`; trùng lịch → `409`).
    - Báo cáo `date=2026-12-18` (3/8 phòng, 38%, doanh thu `2.200.000`, phạt huỷ `0`) và `date=2026-12-16` (3/8 phòng, 38%, doanh thu `2.200.000`, phạt huỷ `400.000`); thiếu/sai ngày → `400`.

## Bước 4: Kiểm chứng tổng thể, phản biện `sample-agent.diff` và hoàn thiện `submission.md`
- Nạp lại `init.sql` sạch, chạy toàn bộ kịch bản kiểm thử thật trên Backend + MySQL + Frontend (mở trên trình duyệt, kiểm tra F5 giữ dữ liệu và Console không có lỗi đỏ).
- Chạy `npm run build` ở `frontend/`.
- Điền đầy đủ bằng chứng thật và bảng 3 lỗi của `sample-agent.diff` vào `submission.md`.
- Kiểm tra `git log --oneline`, `git diff --stat`, `git status` sạch sẽ và commit cuối cùng.
