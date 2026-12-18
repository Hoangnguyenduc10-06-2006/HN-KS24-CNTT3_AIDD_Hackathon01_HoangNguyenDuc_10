# Đặc tả chức năng — HomeNest Booking (Đề số 10)

## 1. Quy ước nền của hệ thống
- Ngày hệ thống: `TODAY = 2026-12-18` (đọc qua cấu hình `homenest.today` từ `.env`, không sửa giá trị và không viết cứng trong logic).
- Kỳ ở của một đơn: tập các đêm `D` thoả `checkInDate <= D < checkOutDate`. Số đêm = `checkOutDate - checkInDate`.
- Đơn giá và tiền phòng: `nightlyRate` là giá đêm của phòng tại thời điểm đặt; `roomCharge = số đêm × nightlyRate` (khách đã trả trước toàn bộ).
- Quy tắc trùng phòng: hai đơn cùng phòng trùng nhau khi `checkInA < checkOutB && checkInB < checkOutA` (trả phòng ngày X và nhận phòng ngày X không trùng). Chỉ các đơn `BOOKED` hoặc `CHECKED_IN` giữ phòng; `CANCELLED` và `CHECKED_OUT` không giữ phòng.
- Số ngày báo trước: `noticeDays = checkInDate - TODAY` (tính theo `ChronoUnit.DAYS.between(today, checkInDate)`).
- Tiền tệ: số nguyên VND, làm tròn nửa lên (`HALF_UP`, `0.5` làm tròn lên).
- Định dạng lỗi thống nhất: `{ "error": "..." }` với mã `400` (dữ liệu sai), `404` (không tìm thấy), `409` (vi phạm trạng thái hoặc quy tắc nghiệp vụ).

---

## 2. Yêu cầu 4.1 — Sửa lỗi lọc theo ngày, lọc theo số đêm và nhận phòng

### 2.1. `GET /api/bookings`
Tham số truy vấn (đều tuỳ chọn, kết hợp đồng thời theo phép AND, kết quả sắp xếp tăng dần theo `id`):
- `status`: một trong `BOOKED`, `CHECKED_IN`, `CHECKED_OUT`, `CANCELLED`. Giá trị khác → `400`.
- `date`: định dạng `YYYY-MM-DD`, ngày hợp lệ theo lịch. Sai định dạng hoặc ngày không tồn tại (VD `2026-02-30`) → `400`.
  - Điều kiện lọc (sửa lỗi cũ): `checkInDate <= D < checkOutDate` (`!checkInDate.isAfter(D) && checkOutDate.isAfter(D)`).
  - Đơn nhận phòng đúng ngày `D` **được giữ** (VD `D = 2026-12-18` giữ đơn `#1`).
  - Đơn trả phòng đúng ngày `D` **bị loại** (VD `D = 2026-12-18` loại đơn `#4`).
- `minNights`: chuỗi biểu diễn số nguyên dương `>= 1` (chỉ gồm chữ số, giá trị `>= 1`).
  - Điều kiện lọc: `ChronoUnit.DAYS.between(checkInDate, checkOutDate) >= minNights` (đơn có đúng `minNights` đêm vẫn được giữ).
  - Giá trị `0`, số âm (`-1`), số thập phân (`2.5`), chữ (`abc`), ký tự đặc biệt hoặc dấu cách → `400`.

### 2.2. `POST /api/bookings/{id}/check-in`
Chuyển đơn đặt phòng từ `BOOKED` sang `CHECKED_IN`.
- Response thành công (`200 OK`): `{ "booking": { ... } }`.
- Trường hợp biên & lỗi:
  - Không tồn tại đơn với `id` → `404`.
  - Trạng thái đơn khác `BOOKED` (`CHECKED_IN`, `CHECKED_OUT`, `CANCELLED`) → `409`.
  - Chưa tới ngày nhận phòng (`TODAY < checkInDate`) → `409`.
  - Hôm nay đã là ngày trả phòng hoặc sau đó (`TODAY >= checkOutDate`) → `409`.
  - Khách đến đúng ngày nhận phòng (`TODAY == checkInDate`) → thành công (`200`).
  - Khách đến trễ nhưng chưa tới ngày trả phòng (`checkInDate < TODAY < checkOutDate`, VD đơn `#14` kỳ `12-17 → 12-19`) → thành công (`200`).

### 2.3. Giao diện React (4.1)
- Bổ sung ô nhập `Số đêm tối thiểu` (`minNights`) trên thanh lọc, kết hợp với lọc trạng thái và lọc ngày.
- Bổ sung nút `Nhận phòng` trên dòng đơn `BOOKED`; cập nhật bảng và thông báo kết quả/lỗi rõ ràng.

---

## 3. Yêu cầu 4.2 — Đổi ngày nhận phòng có tính phí và lưu lịch sử

### 3.1. Thiết kế bảng lịch sử MySQL: `date_change_histories`
Ánh xạ bởi JPA Entity `DateChangeHistory` (tự động tạo qua `spring.jpa.hibernate.ddl-auto=update`, không sửa `init.sql`):
- `id` (`BIGINT AUTO_INCREMENT PRIMARY KEY`)
- `booking_id` (`BIGINT NOT NULL`, khóa ngoại tham chiếu `bookings(id)`)
- `old_check_in_date` (`DATE NOT NULL`) — ngày nhận phòng cũ
- `new_check_in_date` (`DATE NOT NULL`) — ngày nhận phòng mới
- `notice_days` (`INT NOT NULL`) — số ngày báo trước (`oldCheckInDate - TODAY`)
- `fee` (`INT NOT NULL`) — phí đổi ngày của lần đổi này (VND)
- `changed_date` (`DATE NOT NULL`) — ngày thực hiện đổi (`TODAY`)

### 3.2. `POST /api/bookings/{id}/change-date`
Request body: `{ "newCheckInDate": "YYYY-MM-DD" }`.

Thứ tự kiểm tra & trường hợp biên:
1. Không tồn tại đơn `id` → `404`.
2. `newCheckInDate` thiếu, sai định dạng `YYYY-MM-DD` hoặc ngày không có thật (VD `2026-02-29`, `2026-13-01`) → `400`.
3. Trạng thái đơn khác `BOOKED` (`CHECKED_IN`, `CHECKED_OUT`, `CANCELLED`) → `409`.
4. `newCheckInDate < TODAY` → `400`.
5. `newCheckInDate == oldCheckInDate` → `400`.
6. Đã qua ngày nhận phòng hiện tại (`oldCheckInDate < TODAY`, VD đơn `#14`) → `409`.
7. Số lần đổi đã đạt tối đa (`changeCount >= 2`, VD đơn `#9`) → `409`.
8. Giữ nguyên số đêm: `nights = oldCheckOutDate - oldCheckInDate`, `newCheckOutDate = newCheckInDate + nights`.
9. Kiểm tra trùng phòng trên cùng `room.id` với các đơn khác (`other.id != booking.id`) có trạng thái `BOOKED` hoặc `CHECKED_IN`:
   - Nếu `staysOverlap(newCheckInDate, newCheckOutDate, other.checkInDate, other.checkOutDate)` → `409`.
   - Đơn `CANCELLED` hoặc `CHECKED_OUT` **không** chặn đổi ngày.
   - Đơn khác nhận phòng đúng ngày `newCheckOutDate` hoặc trả phòng đúng ngày `newCheckInDate` **không** trùng (cho phép đổi).

Tính phí đổi ngày theo `noticeDays = ChronoUnit.DAYS.between(today, oldCheckInDate)`:
- `noticeDays >= 7`: `fee = 0`.
- `3 <= noticeDays <= 6`: `fee = round(roomCharge × 10%)` (`HALF_UP`).
- `0 <= noticeDays <= 2`: `fee = round(roomCharge × 25%)` (`HALF_UP`).

Cập nhật trong giao dịch (`@Transactional`):
- `checkInDate = newCheckInDate`, `checkOutDate = newCheckOutDate`.
- `changeCount = changeCount + 1`.
- `changeFee = changeFee + fee` (chỉ cộng **một lần**).
- Thêm 1 bản ghi vào `date_change_histories`.

Response (`200 OK`):
```json
{
  "booking": { ... },
  "fee": 165000,
  "history": [
    {
      "id": 1,
      "bookingId": 6,
      "oldCheckInDate": "2026-12-22",
      "newCheckInDate": "2026-12-26",
      "noticeDays": 4,
      "fee": 165000,
      "changedDate": "2026-12-18"
    }
  ]
}
```

### 3.3. `GET /api/bookings/{id}` và `GET /api/bookings/{id}/history`
- `GET /api/bookings/{id}` trả `{ "booking": ..., "history": [...] }` (sắp xếp tăng dần theo `id`); không tồn tại → `404`.
- `GET /api/bookings/{id}/history` trả `{ "bookingId": id, "history": [...] }`; không tồn tại → `404`.

### 3.4. Giao diện React (4.2)
- Nút `Đổi ngày` trên đơn `BOOKED` mở biểu mẫu nhập `newCheckInDate`, gửi yêu cầu, hiển thị phí vừa thu và tự động cập nhật bảng + lịch sử.
- Nút `Lịch sử` trên mỗi đơn hiển thị toàn bộ lịch sử đổi ngày lấy từ MySQL; tải lại trang vẫn xem được đầy đủ.

---

## 4. Yêu cầu 4.3 — Huỷ đặt phòng, quy tắc tự quyết đổi phòng cùng hạng và báo cáo theo ngày

### 4.1. `POST /api/bookings/{id}/cancel`
Thứ tự kiểm tra & trường hợp biên:
1. Không tồn tại đơn `id` → `404`.
2. Trạng thái khác `BOOKED` → `409`.
3. Đã qua ngày nhận phòng (`checkInDate < TODAY`) → `409`. Huỷ đúng ngày nhận phòng (`checkInDate == TODAY`, `noticeDays == 0`) vẫn được phép.

Tính phí phạt và tiền hoàn:
- `noticeDays = ChronoUnit.DAYS.between(today, checkInDate)`:
  - `noticeDays >= 7` → `0` đêm phạt.
  - `3 <= noticeDays <= 6` → `1` đêm phạt.
  - `0 <= noticeDays <= 2` → `2` đêm phạt.
- Số đêm phạt thực tế: `effectivePenaltyNights = Math.min(penaltyNights, stayNights)` (không vượt quá số đêm của đơn).
- `cancelFee = effectivePenaltyNights × nightlyRate`.
- `refundAmount = roomCharge - cancelFee`.
- Phí đổi ngày (`changeFee`) đã thu trước đó **không được hoàn** (giữ nguyên cột `changeFee`).
- Lưu `cancelFee`, `refundAmount`, `status = CANCELLED`, `cancelledDate = TODAY`.
- Sau khi `CANCELLED`: mọi yêu cầu `check-in`, `change-date`, `cancel`, hoặc `change-room` trên đơn đó đều trả `409`.

Response (`200 OK`): `{ "booking": { ... }, "cancelFee": ..., "refundAmount": ... }`.

### 4.2. Quy tắc tự quyết — Đổi sang phòng khác cùng hạng (`POST /api/bookings/{id}/change-room`)

- **Câu hỏi nghiệp vụ:**
  Khi khách muốn đổi sang một phòng khác cùng hạng (ví dụ phòng đang ở bị hỏng điều hoà hoặc sự cố tiện nghi):
  1. Hệ thống có cho phép đổi phòng không?
  2. Đơn ở trạng thái nào được phép đổi?
  3. Nếu giá đêm của hai phòng cùng hạng khác nhau (VD `Room 201` 800.000 VND và `Room 203` 900.000 VND đều thuộc hạng `DELUXE`) thì tính tiền thế nào?
  4. Việc đổi phòng có tính vào số lần đổi ngày (`changeCount`) không?

- **Quyết định:**
  1. **Có cho phép đổi** thông qua API `POST /api/bookings/{id}/change-room` với body `{ "newRoomId": <number> }`.
  2. **Trạng thái được đổi:** Chỉ cho phép đơn ở trạng thái `BOOKED` (chưa qua ngày nhận phòng: `checkInDate >= TODAY`) hoặc `CHECKED_IN` (chưa tới ngày trả phòng: `TODAY < checkOutDate`). Đơn `CHECKED_OUT`, `CANCELLED` hoặc đã quá hạn tương ứng → `409`.
  3. **Điều kiện phòng đích:**
     - `newRoomId` thiếu/null → `400`.
     - `newRoomId` trùng với phòng hiện tại của đơn → `400`.
     - Không tìm thấy đơn `id` hoặc không tìm thấy phòng `newRoomId` → `404`.
     - Phòng đích **phải cùng hạng (`roomType`)** với phòng hiện tại (`STANDARD` ↔ `STANDARD`, `DELUXE` ↔ `DELUXE`); khác hạng → `409`.
     - Phòng đích phải **trống** toàn bộ kỳ ở `[checkInDate, checkOutDate)` đối với các đơn `BOOKED`/`CHECKED_IN` khác (bỏ qua chính đơn đang đổi và bỏ qua đơn `CANCELLED`/`CHECKED_OUT`); bị trùng → `409`.
  4. **Cách tính tiền khi hai phòng cùng hạng khác giá đêm:** **Giữ nguyên `nightlyRate` và `roomCharge` ban đầu** của đơn (không thu thêm chênh lệch, không hoàn tiền).
  5. **Không tính vào số lần đổi ngày:** Không tăng `changeCount` và không phát sinh `changeFee`.

- **Lý do:**
  Trong vận hành homestay thực tế, nhu cầu đổi phòng cùng hạng thường phát sinh từ sự cố kỹ thuật tại phòng (hỏng điều hoà, rò nước) ngay khi khách đang ở (`CHECKED_IN`) hoặc sắp nhận phòng (`BOOKED`). Cho phép đổi sang phòng trống cùng hạng mà giữ nguyên mức giá đã thanh toán trước vừa bảo đảm trải nghiệm khách hàng, không gây phức tạp hoàn/thu thêm chênh lệch khi khách đã trả trước, giữ nhất quán doanh thu phòng đã ghi nhận, vừa tách bạch hoàn toàn khỏi giới hạn 2 lần đổi ngày nhận phòng (`changeCount`).

- **Ca kiểm (Test cases):**
  - *Thành công (đơn `CHECKED_IN`, khác giá đêm cùng hạng):* Đơn `#3` (Room 201, `DELUXE`, 800.000/đêm, `2026-12-16 → 2026-12-19`, `CHECKED_IN`, `roomCharge = 2.400.000`) gọi `POST /api/bookings/3/change-room` với `{"newRoomId": 7}` (Room 203, `DELUXE`, 900.000/đêm, trống giai đoạn `12-16 → 12-19`) → `200 OK`, `booking.room.id = 7`, giữ nguyên `nightlyRate = 800000`, `roomCharge = 2400000`, `changeCount = 0`.
  - *Lỗi khác hạng (`409`):* Đơn `#3` (`DELUXE`) đổi sang Room 101 (`id = 1`, `STANDARD`) → `409`.
  - *Lỗi trùng lịch (`409`):* Đơn `#3` (`12-16 → 12-19`) đổi sang Room 202 (`id = 6`, `DELUXE`) có đơn `#4` (`12-17 → 12-18`, `CHECKED_IN`) đang giữ → `409`.
  - *Lỗi trạng thái (`409`):* Đơn `#11` (`CANCELLED`) hoặc `#10` (`CHECKED_OUT`) đổi phòng → `409`.
  - *Lỗi trùng phòng cũ (`400`):* Đơn `#3` đổi sang chính `newRoomId = 5` → `400`.
  - *Lỗi không tồn tại (`404`):* `id = 999` hoặc `newRoomId = 999` → `404`.

### 4.3. Báo cáo theo ngày (`GET /api/reports/daily?date=YYYY-MM-DD`)
- `date` thiếu, rỗng, sai định dạng hoặc ngày không hợp lệ → `400`.
- `totalRooms`: tổng số phòng hiện có trong bảng `rooms`.
- Các đơn có khách đêm `D`: tất cả đơn có `status != CANCELLED` (bao gồm `BOOKED`, `CHECKED_IN`, `CHECKED_OUT`) thoả `checkInDate <= D < checkOutDate`.
- `occupiedRooms`: số đơn có khách đêm `D`.
- `occupancyRate` (%): nếu `totalRooms == 0` trả `0`; ngược lại `round(occupiedRooms × 100 / totalRooms)` theo `HALF_UP` (VD `3 / 8 = 37.5% → 38`).
- `roomRevenue`: tổng `nightlyRate` của các đơn có khách đêm `D`.
- `cancelFeeRevenue`: tổng `cancelFee` của các đơn có `status == CANCELLED` và `cancelledDate == D`.

Response (`200 OK`):
```json
{
  "date": "2026-12-18",
  "occupiedRooms": 3,
  "totalRooms": 8,
  "occupancyRate": 38,
  "roomRevenue": 2200000,
  "cancelFeeRevenue": 0
}
```

### 4.4. Giao diện React (4.3)
- Nút `Huỷ đơn` trên đơn `BOOKED` kèm xác nhận và hiển thị phí huỷ + tiền hoàn.
- Nút `Đổi phòng` trên đơn `BOOKED` và `CHECKED_IN` cho phép chọn phòng cùng hạng để đổi.
- Khu vực **Báo cáo theo ngày**: chọn ngày (mặc định là `TODAY`), hiển thị đủ 4 chỉ số (Số phòng có khách, Công suất %, Doanh thu phòng, Tiền phạt huỷ) và tự cập nhật khi dữ liệu đơn thay đổi.

---

## 5. Phạm vi không làm (Out of Scope)
- Không xây dựng đăng nhập, phân quyền tài khoản (ứng dụng nội bộ dùng trực tiếp cho lễ tân).
- Không xây dựng luồng trả phòng (`CHECKED_OUT`), quản lý thêm/sửa/xoá phòng, hoặc đổi sang phòng **khác hạng** (`STANDARD` ↔ `DELUXE`).
- Không thay đổi cấu hình ngày hệ thống `HOMENEST_TODAY=2026-12-18`, không chỉnh sửa `database/init.sql` và không chỉnh sửa `sample-agent.diff`.
- Không làm cổng thanh toán trực tuyến, hoá đơn/biên lai PDF, xuất Excel hay thông báo email/SMS.
- Không thêm thư viện UI bên ngoài nặng; giữ kiến trúc React + Vite tối giản như starter-kit.
