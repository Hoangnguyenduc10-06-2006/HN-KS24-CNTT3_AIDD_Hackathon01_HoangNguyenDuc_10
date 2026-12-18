# PHIẾU NỘP BÀI – HACKATHON 01

- **Mã đề:** 10
- **Họ và tên:** Hoàng Nguyên Đức
- **Lớp:** HN-KS24-CNTT3
- **Link repository GitHub:** https://github.com/Hoangnguyenduc10-06-2006/HN-KS24-CNTT3_AIDD_Hackathon01_HoangNguyenDuc_10
- **Hệ điều hành:** Windows
- **Phiên bản Java, Node.js:** OpenJDK 21.0.12 (Gradle toolchain Java 17.0.18), Node.js v22.19.0 (npm 10.9.3)

---

## 1. Tài liệu chuẩn bị trước khi giao việc cho agent (mục 4.5)

Ghi đường dẫn các tệp quy ước dự án, đặc tả và kế hoạch trong repository (giảng viên chấm trực tiếp trên các tệp này). Ghi rõ tệp và mục chứa quyết định của bạn về trường hợp khách đổi sang phòng khác cùng hạng (mục 4.3):

```text
- Quy ước dự án cho agent: AGENTS.md
- Tài liệu đặc tả (gồm đầy đủ trường hợp biên và mục 5 "Phạm vi không làm"): docs/SPEC.md
- Kế hoạch triển khai theo từng bước kèm cách kiểm chứng: docs/PLAN.md
- Quy tắc tự quyết về trường hợp khách đổi sang phòng khác cùng hạng (mục 4.3):
  Tệp docs/SPEC.md -> Mục "4.2. Quy tắc tự quyết — Đổi sang phòng khác cùng hạng (POST /api/bookings/{id}/change-room)"
  (nêu rõ câu hỏi nghiệp vụ, quyết định cho phép đổi sang phòng trống cùng hạng với đơn BOOKED/CHECKED_IN, giữ nguyên nightlyRate & roomCharge ban đầu, không tính vào changeCount, lý do nghiệp vụ và các ca kiểm).
```

---

## 2. Bằng chứng chạy thật – mục 4.1 (Lọc theo ngày, theo số đêm, nhận phòng)

Ghi đầu vào và kết quả chạy thật: ca thành công và ca lỗi (VD: lọc ngày `2026-12-18`, lọc số đêm tối thiểu, số đêm sai, nhận phòng đơn chưa tới ngày, nhận phòng đơn không tồn tại).

```shell
# Chạy sau khi nạp lại homenest-booking/database/init.sql và khởi động Backend (gradlew.bat bootRun)
curl.exe -s -X GET "http://localhost:8080/api/bookings?date=2026-12-18"
curl.exe -s -X GET "http://localhost:8080/api/bookings?date=2026-12-18&status=BOOKED"
curl.exe -s -X GET "http://localhost:8080/api/bookings?minNights=3&status=BOOKED"
curl.exe -s -X GET "http://localhost:8080/api/bookings?minNights=0"
curl.exe -s -X GET "http://localhost:8080/api/bookings?minNights=2.5"
curl.exe -s -X GET "http://localhost:8080/api/bookings?minNights=abc"
curl.exe -s -X POST "http://localhost:8080/api/bookings/2/check-in"
curl.exe -s -X POST "http://localhost:8080/api/bookings/3/check-in"
curl.exe -s -X POST "http://localhost:8080/api/bookings/999/check-in"
curl.exe -s -X POST "http://localhost:8080/api/bookings/1/check-in"
curl.exe -s -X POST "http://localhost:8080/api/bookings/14/check-in"
```

```text
=== 1) GET /api/bookings?date=2026-12-18 (trả đủ #1 nhận ngày 12-18, #3, #14; loại #4 trả phòng 12-18) ===
HTTP 200
{"bookings":[{"id":1,"room":{"id":1,"name":"Room 101","roomType":"STANDARD","nightlyRate":400000},"guestName":"Nguyen Minh Anh","checkInDate":"2026-12-18","checkOutDate":"2026-12-20","nightlyRate":400000,"roomCharge":800000,"status":"BOOKED","changeCount":0,"changeFee":0,"cancelFee":0,"refundAmount":0,"cancelledDate":null},{"id":3,"room":{"id":5,"name":"Room 201","roomType":"DELUXE","nightlyRate":800000},"guestName":"Le Thu Ha","checkInDate":"2026-12-16","checkOutDate":"2026-12-19","nightlyRate":800000,"roomCharge":2400000,"status":"CHECKED_IN","changeCount":0,"changeFee":0,"cancelFee":0,"refundAmount":0,"cancelledDate":null},{"id":14,"room":{"id":8,"name":"Room 204","roomType":"DELUXE","nightlyRate":1000000},"guestName":"Cao Minh Tri","checkInDate":"2026-12-17","checkOutDate":"2026-12-19","nightlyRate":1000000,"roomCharge":2000000,"status":"BOOKED","changeCount":0,"changeFee":0,"cancelFee":0,"refundAmount":0,"cancelledDate":null}]}

=== 2) GET /api/bookings?date=2026-12-18&status=BOOKED (trả #1, #14) ===
HTTP 200
{"bookings":[{"id":1,"room":{"id":1,"name":"Room 101","roomType":"STANDARD","nightlyRate":400000},"guestName":"Nguyen Minh Anh","checkInDate":"2026-12-18","checkOutDate":"2026-12-20","nightlyRate":400000,"roomCharge":800000,"status":"BOOKED","changeCount":0,"changeFee":0,"cancelFee":0,"refundAmount":0,"cancelledDate":null},{"id":14,"room":{"id":8,"name":"Room 204","roomType":"DELUXE","nightlyRate":1000000},"guestName":"Cao Minh Tri","checkInDate":"2026-12-17","checkOutDate":"2026-12-19","nightlyRate":1000000,"roomCharge":2000000,"status":"BOOKED","changeCount":0,"changeFee":0,"cancelFee":0,"refundAmount":0,"cancelledDate":null}]}

=== 3) GET /api/bookings?minNights=3&status=BOOKED (trả #6, #12, #20) ===
HTTP 200
{"bookings":[{"id":6,"room":{"id":4,"name":"Room 104","roomType":"STANDARD","nightlyRate":550000},"guestName":"Vo Lan Chi","checkInDate":"2026-12-22","checkOutDate":"2026-12-25","nightlyRate":550000,"roomCharge":1650000,"status":"BOOKED","changeCount":0,"changeFee":0,"cancelFee":0,"refundAmount":0,"cancelledDate":null},{"id":12,"room":{"id":3,"name":"Room 103","roomType":"STANDARD","nightlyRate":500000},"guestName":"Trinh Van Long","checkInDate":"2026-12-20","checkOutDate":"2026-12-23","nightlyRate":500000,"roomCharge":1500000,"status":"BOOKED","changeCount":0,"changeFee":0,"cancelFee":0,"refundAmount":0,"cancelledDate":null},{"id":20,"room":{"id":5,"name":"Room 201","roomType":"DELUXE","nightlyRate":800000},"guestName":"To Gia Bao","checkInDate":"2026-12-27","checkOutDate":"2026-12-30","nightlyRate":800000,"roomCharge":2400000,"status":"BOOKED","changeCount":0,"changeFee":0,"cancelFee":0,"refundAmount":0,"cancelledDate":null}]}

=== 4) Lọc minNights sai (0, 2.5, abc) ===
HTTP 400 -> {"error":"minNights must be an integer >= 1"} (cả 3 trường hợp)

=== 5) Nhận phòng #2 (chưa tới ngày nhận phòng 2026-12-19) ===
HTTP 409 -> {"error":"Check-in is only allowed when checkInDate <= TODAY < checkOutDate"}

=== 6) Nhận phòng #3 (đang ở trạng thái CHECKED_IN) ===
HTTP 409 -> {"error":"Only BOOKED bookings can be checked in"}

=== 7) Nhận phòng #999 (không tồn tại) ===
HTTP 404 -> {"error":"Booking not found"}

=== 8) Nhận phòng #1 (đúng ngày nhận 2026-12-18) ===
HTTP 200 -> {"booking":{"id":1,"room":{"id":1,"name":"Room 101","roomType":"STANDARD","nightlyRate":400000},"guestName":"Nguyen Minh Anh","checkInDate":"2026-12-18","checkOutDate":"2026-12-20","nightlyRate":400000,"roomCharge":800000,"status":"CHECKED_IN","changeCount":0,"changeFee":0,"cancelFee":0,"refundAmount":0,"cancelledDate":null}}

=== 9) Nhận phòng #14 (khách đến trễ: nhận 12-17, trả 12-19, hôm nay 12-18) ===
HTTP 200 -> {"booking":{"id":14,"room":{"id":8,"name":"Room 204","roomType":"DELUXE","nightlyRate":1000000},"guestName":"Cao Minh Tri","checkInDate":"2026-12-17","checkOutDate":"2026-12-19","nightlyRate":1000000,"roomCharge":2000000,"status":"CHECKED_IN","changeCount":0,"changeFee":0,"cancelFee":0,"refundAmount":0,"cancelledDate":null}}
```

---

## 3. Bằng chứng chạy thật – mục 4.2 (Đổi ngày nhận phòng và lịch sử)

Ghi các ca: báo trước từ 7 ngày, báo trước 3–6 ngày, báo trước 0–2 ngày, trùng đơn khác của cùng phòng, đổi lần 3, ngày mới sai, đã qua ngày nhận phòng, xem lịch sử.

```shell
# Báo trước >= 7 ngày (#5: 9 ngày -> phí 0)
curl.exe -s -X POST "http://localhost:8080/api/bookings/5/change-date" -H "Content-Type: application/json" -d '{\"newCheckInDate\":\"2026-12-29\"}'
# Báo trước 3-6 ngày (#6: 4 ngày -> phí 10% = 165.000)
curl.exe -s -X POST "http://localhost:8080/api/bookings/6/change-date" -H "Content-Type: application/json" -d '{\"newCheckInDate\":\"2026-12-26\"}'
# Trùng đơn khác đang giữ cùng phòng (#7 sang 12-23..12-25 trùng #8 12-24..12-26 -> 409)
curl.exe -s -X POST "http://localhost:8080/api/bookings/7/change-date" -H "Content-Type: application/json" -d '{\"newCheckInDate\":\"2026-12-23\"}'
# Báo trước 0-2 ngày & sát ngày nhận phòng đơn #8 (#7 sang 12-22..12-24 -> phí 25% = 450.000)
curl.exe -s -X POST "http://localhost:8080/api/bookings/7/change-date" -H "Content-Type: application/json" -d '{\"newCheckInDate\":\"2026-12-22\"}'
# Lần đổi 2 của #7 trùng đơn #21 đã CANCELLED (12-28..12-30 -> không bị chặn, phí 10% = 180.000, tổng changeFee = 630.000)
curl.exe -s -X POST "http://localhost:8080/api/bookings/7/change-date" -H "Content-Type: application/json" -d '{\"newCheckInDate\":\"2026-12-28\"}'
# Đổi lần 3 (#7 và #9 -> 409)
curl.exe -s -X POST "http://localhost:8080/api/bookings/7/change-date" -H "Content-Type: application/json" -d '{\"newCheckInDate\":\"2026-12-20\"}'
curl.exe -s -X POST "http://localhost:8080/api/bookings/9/change-date" -H "Content-Type: application/json" -d '{\"newCheckInDate\":\"2026-12-26\"}'
# Ngày mới sai / trước TODAY / trùng ngày cũ (#2 -> 400)
curl.exe -s -X POST "http://localhost:8080/api/bookings/2/change-date" -H "Content-Type: application/json" -d '{\"newCheckInDate\":\"2026-02-30\"}'
curl.exe -s -X POST "http://localhost:8080/api/bookings/2/change-date" -H "Content-Type: application/json" -d '{\"newCheckInDate\":\"2026-12-17\"}'
curl.exe -s -X POST "http://localhost:8080/api/bookings/2/change-date" -H "Content-Type: application/json" -d '{\"newCheckInDate\":\"2026-12-19\"}'
# Đã qua ngày nhận phòng (#14 trước khi check-in -> 409), sai trạng thái (#3 -> 409), không tồn tại (#999 -> 404)
curl.exe -s -X POST "http://localhost:8080/api/bookings/14/change-date" -H "Content-Type: application/json" -d '{\"newCheckInDate\":\"2026-12-25\"}'
curl.exe -s -X POST "http://localhost:8080/api/bookings/3/change-date" -H "Content-Type: application/json" -d '{\"newCheckInDate\":\"2026-12-25\"}'
curl.exe -s -X POST "http://localhost:8080/api/bookings/999/change-date" -H "Content-Type: application/json" -d '{\"newCheckInDate\":\"2026-12-25\"}'
# Xem lịch sử qua API và trực tiếp trong MySQL
curl.exe -s -X GET "http://localhost:8080/api/bookings/7"
mysql -u root -p -D homenest_db -e "SELECT * FROM date_change_histories ORDER BY id;"
```

```text
=== 1) Đổi ngày #5 (báo trước 9 ngày >= 7 -> phí 0) ===
HTTP 200
{"fee":0,"history":[{"id":1,"bookingId":5,"oldCheckInDate":"2026-12-27","newCheckInDate":"2026-12-29","noticeDays":9,"fee":0,"changedDate":"2026-12-18"}],"booking":{"id":5,"room":{"id":3,"name":"Room 103","roomType":"STANDARD","nightlyRate":500000},"guestName":"Do Hai Nam","checkInDate":"2026-12-29","checkOutDate":"2026-12-31","nightlyRate":500000,"roomCharge":1000000,"status":"BOOKED","changeCount":1,"changeFee":0,"cancelFee":0,"refundAmount":0,"cancelledDate":null}}

=== 2) Đổi ngày #6 (báo trước 4 ngày -> phí 10% = 165.000) ===
HTTP 200
{"fee":165000,"history":[{"id":2,"bookingId":6,"oldCheckInDate":"2026-12-22","newCheckInDate":"2026-12-26","noticeDays":4,"fee":165000,"changedDate":"2026-12-18"}],"booking":{"id":6,"room":{"id":4,"name":"Room 104","roomType":"STANDARD","nightlyRate":550000},"guestName":"Vo Lan Chi","checkInDate":"2026-12-26","checkOutDate":"2026-12-29","nightlyRate":550000,"roomCharge":1650000,"status":"BOOKED","changeCount":1,"changeFee":165000,"cancelFee":0,"refundAmount":0,"cancelledDate":null}}

=== 3) Đổi ngày #7 sang 2026-12-23 (trùng #8 12-24..12-26 trên Room 203) ===
HTTP 409 -> {"error":"Room is already booked by another guest for the new nights"}

=== 4) Đổi ngày #7 lần 1 sang 2026-12-22 (trả 12-24 sát #8; báo trước 2 ngày -> phí 25% = 450.000) ===
HTTP 200
{"fee":450000,"history":[{"id":3,"bookingId":7,"oldCheckInDate":"2026-12-20","newCheckInDate":"2026-12-22","noticeDays":2,"fee":450000,"changedDate":"2026-12-18"}],"booking":{"id":7,"room":{"id":7,"name":"Room 203","roomType":"DELUXE","nightlyRate":900000},"guestName":"Hoang Duc Anh","checkInDate":"2026-12-22","checkOutDate":"2026-12-24","nightlyRate":900000,"roomCharge":1800000,"status":"BOOKED","changeCount":1,"changeFee":450000,"cancelFee":0,"refundAmount":0,"cancelledDate":null}}

=== 5) Đổi ngày #7 lần 2 sang 2026-12-28 (trùng #21 đã CANCELLED -> được phép; báo trước 4 ngày -> phí 10% = 180.000, tổng changeFee = 630.000) ===
HTTP 200
{"fee":180000,"history":[{"id":3,"bookingId":7,"oldCheckInDate":"2026-12-20","newCheckInDate":"2026-12-22","noticeDays":2,"fee":450000,"changedDate":"2026-12-18"},{"id":4,"bookingId":7,"oldCheckInDate":"2026-12-22","newCheckInDate":"2026-12-28","noticeDays":4,"fee":180000,"changedDate":"2026-12-18"}],"booking":{"id":7,"room":{"id":7,"name":"Room 203","roomType":"DELUXE","nightlyRate":900000},"guestName":"Hoang Duc Anh","checkInDate":"2026-12-28","checkOutDate":"2026-12-30","nightlyRate":900000,"roomCharge":1800000,"status":"BOOKED","changeCount":2,"changeFee":630000,"cancelFee":0,"refundAmount":0,"cancelledDate":null}}

=== 6) Đổi lần 3 (#7 và #9) ===
HTTP 409 -> {"error":"Maximum number of date changes (2) reached"}

=== 7) Ngày mới sai / trước TODAY / trùng ngày cũ (#2) ===
2026-02-30 -> HTTP 400: {"error":"newCheckInDate is not a valid calendar date"}
2026-12-17 -> HTTP 400: {"error":"newCheckInDate cannot be before today"}
2026-12-19 -> HTTP 400: {"error":"newCheckInDate must be different from current checkInDate"}

=== 8) Đã qua ngày nhận phòng (#14), sai trạng thái (#3), không tồn tại (#999) ===
#14 -> HTTP 409: {"error":"Current check-in date has already passed"}
#3  -> HTTP 409: {"error":"Only BOOKED bookings can change check-in date"}
#999 -> HTTP 404: {"error":"Booking not found"}

=== 9) Xem lịch sử đơn #7 (GET /api/bookings/7) và truy vấn bảng MySQL date_change_histories ===
HTTP 200 -> {"history":[{"id":3,"bookingId":7,"oldCheckInDate":"2026-12-20","newCheckInDate":"2026-12-22","noticeDays":2,"fee":450000,"changedDate":"2026-12-18"},{"id":4,"bookingId":7,"oldCheckInDate":"2026-12-22","newCheckInDate":"2026-12-28","noticeDays":4,"fee":180000,"changedDate":"2026-12-18"}], ...}

MySQL:
id  booking_id  changed_date  fee     new_check_in_date  notice_days  old_check_in_date
1   5           2026-12-18    0       2026-12-29         9            2026-12-27
2   6           2026-12-18    165000  2026-12-26         4            2026-12-22
3   7           2026-12-18    450000  2026-12-22         2            2026-12-20
4   7           2026-12-18    180000  2026-12-28         4            2026-12-22

(Đã kiểm tra trên trình duyệt http://localhost:5173: đổi ngày đơn #2 sang 2026-12-21, tải lại trang F5, nhấn "Lịch sử (1)" vẫn hiển thị đủ bản ghi từ MySQL, 0 lỗi Console.)
```

---

## 4. Bằng chứng chạy thật – mục 4.3 (Huỷ đặt phòng và báo cáo)

Ghi các ca: huỷ báo trước từ 7 ngày, huỷ báo trước 3–6 ngày, huỷ báo trước 0–2 ngày, đơn 1 đêm bị phạt tối đa 1 đêm, huỷ đơn không ở trạng thái `BOOKED`, gọi API đổi phòng cùng hạng (theo quyết định của bạn), báo cáo một ngày, báo cáo sai tham số.

```shell
# Báo cáo ban đầu (init.sql gốc) và ca lỗi tham số
curl.exe -s -X GET "http://localhost:8080/api/reports/daily?date=2026-12-18"
curl.exe -s -X GET "http://localhost:8080/api/reports/daily?date=2026-12-16"
curl.exe -s -X GET "http://localhost:8080/api/reports/daily"
curl.exe -s -X GET "http://localhost:8080/api/reports/daily?date=2026-02-30"

# Huỷ đặt phòng: >=7d (#20), 3-6d (#9), 0-2d (#12), đơn 1 đêm (#13), đã qua ngày nhận (#14), sai trạng thái (#3), không tồn tại (#999), thao tác sau CANCELLED (#12)
curl.exe -s -X POST "http://localhost:8080/api/bookings/20/cancel"
curl.exe -s -X POST "http://localhost:8080/api/bookings/9/cancel"
curl.exe -s -X POST "http://localhost:8080/api/bookings/12/cancel"
curl.exe -s -X POST "http://localhost:8080/api/bookings/13/cancel"
curl.exe -s -X POST "http://localhost:8080/api/bookings/14/cancel"
curl.exe -s -X POST "http://localhost:8080/api/bookings/3/cancel"
curl.exe -s -X POST "http://localhost:8080/api/bookings/999/cancel"
curl.exe -s -X POST "http://localhost:8080/api/bookings/12/check-in"
curl.exe -s -X POST "http://localhost:8080/api/bookings/12/change-date" -H "Content-Type: application/json" -d '{\"newCheckInDate\":\"2026-12-26\"}'

# Đổi phòng cùng hạng theo quy tắc tự quyết (docs/SPEC.md mục 4.2)
curl.exe -s -X POST "http://localhost:8080/api/bookings/3/change-room" -H "Content-Type: application/json" -d '{\"newRoomId\":1}'
curl.exe -s -X POST "http://localhost:8080/api/bookings/3/change-room" -H "Content-Type: application/json" -d '{\"newRoomId\":6}'
curl.exe -s -X POST "http://localhost:8080/api/bookings/3/change-room" -H "Content-Type: application/json" -d '{\"newRoomId\":7}'

# Báo cáo ngày 2026-12-18 sau các lệnh huỷ trong ngày
curl.exe -s -X GET "http://localhost:8080/api/reports/daily?date=2026-12-18"
```

```text
=== 1) Báo cáo ngày (dữ liệu init.sql gốc) & sai tham số ===
date=2026-12-18 -> HTTP 200: {"date":"2026-12-18","occupiedRooms":3,"totalRooms":8,"occupancyRate":38,"roomRevenue":2200000,"cancelFeeRevenue":0}
date=2026-12-16 -> HTTP 200: {"date":"2026-12-16","occupiedRooms":3,"totalRooms":8,"occupancyRate":38,"roomRevenue":2200000,"cancelFeeRevenue":400000}
Thiếu date      -> HTTP 400: {"error":"date must be a valid YYYY-MM-DD date"}
date=2026-02-30 -> HTTP 400: {"error":"date is not a valid calendar date"}

=== 2) Huỷ đặt phòng thành công (4 mức biên) ===
#20 (báo trước 9 ngày >= 7): HTTP 200
{"cancelFee":0,"refundAmount":2400000,"booking":{"id":20,"room":{"id":5,"name":"Room 201","roomType":"DELUXE","nightlyRate":800000},"guestName":"To Gia Bao","checkInDate":"2026-12-27","checkOutDate":"2026-12-30","nightlyRate":800000,"roomCharge":2400000,"status":"CANCELLED","changeCount":0,"changeFee":0,"cancelFee":0,"refundAmount":2400000,"cancelledDate":"2026-12-18"}}

#9 (báo trước 5 ngày, 3-6 ngày -> phạt 1 đêm = 450.000, hoàn 450.000, giữ nguyên changeFee = 90.000 không hoàn): HTTP 200
{"cancelFee":450000,"refundAmount":450000,"booking":{"id":9,"room":{"id":2,"name":"Room 102","roomType":"STANDARD","nightlyRate":450000},"guestName":"Dang Quang Vinh","checkInDate":"2026-12-23","checkOutDate":"2026-12-25","nightlyRate":450000,"roomCharge":900000,"status":"CANCELLED","changeCount":2,"changeFee":90000,"cancelFee":450000,"refundAmount":450000,"cancelledDate":"2026-12-18"}}

#12 (báo trước 2 ngày, 3 đêm -> phạt 2 đêm = 1.000.000, hoàn 500.000): HTTP 200
{"cancelFee":1000000,"refundAmount":500000,"booking":{"id":12,"room":{"id":3,"name":"Room 103","roomType":"STANDARD","nightlyRate":500000},"guestName":"Trinh Van Long","checkInDate":"2026-12-20","checkOutDate":"2026-12-23","nightlyRate":500000,"roomCharge":1500000,"status":"CANCELLED","changeCount":0,"changeFee":0,"cancelFee":1000000,"refundAmount":500000,"cancelledDate":"2026-12-18"}}

#13 (báo trước 1 ngày, đơn chỉ 1 đêm -> phạt tối đa 1 đêm = 850.000, hoàn 0): HTTP 200
{"cancelFee":850000,"refundAmount":0,"booking":{"id":13,"room":{"id":6,"name":"Room 202","roomType":"DELUXE","nightlyRate":850000},"guestName":"Mai Phuong Thao","checkInDate":"2026-12-19","checkOutDate":"2026-12-20","nightlyRate":850000,"roomCharge":850000,"status":"CANCELLED","changeCount":0,"changeFee":0,"cancelFee":850000,"refundAmount":0,"cancelledDate":"2026-12-18"}}

=== 3) Ca lỗi huỷ & chặn thao tác sau CANCELLED ===
#14 (đã qua ngày nhận 12-17)     -> HTTP 409: {"error":"Cannot cancel a booking whose check-in date has already passed"}
#3 (đang CHECKED_IN)             -> HTTP 409: {"error":"Only BOOKED bookings can be cancelled"}
#999 (không tồn tại)             -> HTTP 404: {"error":"Booking not found"}
#12 check-in sau khi CANCELLED   -> HTTP 409: {"error":"Only BOOKED bookings can be checked in"}
#12 đổi ngày sau khi CANCELLED   -> HTTP 409: {"error":"Only BOOKED bookings can change check-in date"}

=== 4) API đổi phòng cùng hạng (quy tắc tự quyết) ===
#3 (DELUXE) -> Room 1 (STANDARD, khác hạng): HTTP 409 -> {"error":"Target room must be the same room type (DELUXE)"}
#3 (12-16..12-19) -> Room 6 (DELUXE, trùng #4): HTTP 409 -> {"error":"Target room is already booked for these nights"}
#3 (CHECKED_IN, Room 201 800k) -> Room 7 (Room 203 DELUXE 900k, trống): HTTP 200
{"newRoomId":7,"previousRoomId":5,"booking":{"id":3,"room":{"id":7,"name":"Room 203","roomType":"DELUXE","nightlyRate":900000},"guestName":"Le Thu Ha","checkInDate":"2026-12-16","checkOutDate":"2026-12-19","nightlyRate":800000,"roomCharge":2400000,"status":"CHECKED_IN","changeCount":0,"changeFee":0,"cancelFee":0,"refundAmount":0,"cancelledDate":null}}
(Đổi phòng thành công, giữ nguyên nightlyRate=800000, roomCharge=2400000 và changeCount=0 đúng như đặc tả.)

=== 5) Báo cáo ngày 2026-12-18 sau các lệnh huỷ (#20: 0, #9: 450k, #12: 1.000k, #13: 850k -> tổng phạt 2.300.000) ===
HTTP 200 -> {"date":"2026-12-18","occupiedRooms":3,"totalRooms":8,"occupancyRate":38,"roomRevenue":2200000,"cancelFeeRevenue":2300000}
```

---

## 5. Phản biện mã agent – mục 4.4 (`sample-agent.diff`)

| STT | Đoạn mã lỗi | Hậu quả khi chạy thật (ví dụ bằng dữ liệu mẫu) | Cách sửa đúng |
|---|---|---|---|
| 1 | `BookingService.java` — hàm `changeCheckInDate` (dòng 327 trong `sample-agent.diff`): `long noticeDays = ChronoUnit.DAYS.between(oldCheckInDate, today);` | `ChronoUnit.DAYS.between(a, b)` tính `b - a`, nên viết ngược thứ tự đối số sẽ tính `TODAY - checkInDate`, luôn cho ra số **âm** với đơn nhận phòng trong tương lai. Khi đó điều kiện `noticeDays < 7` luôn đúng và `noticeDays >= 3` luôn sai, khiến mọi đơn đều bị áp mức phí cao nhất 25% và ghi `notice_days` âm vào bảng `date_change_logs`. **Ví dụ dữ liệu mẫu:** Đơn `#5` (`checkInDate = 2026-12-27`, `roomCharge = 1.000.000`, `TODAY = 2026-12-18`) báo trước 9 ngày lẽ ra miễn phí (`0 VND`), nhưng mã lỗi tính `noticeDays = -9` và thu sai `25% = 250.000 VND`; đơn `#6` (`2026-12-22`, báo trước 4 ngày, `roomCharge = 1.650.000`) lẽ ra thu `10% = 165.000 VND`, nhưng bị tính `noticeDays = -4` và thu sai `25% = 412.500 VND`. | Đổi đúng thứ tự tham số thành `long noticeDays = ChronoUnit.DAYS.between(today, oldCheckInDate);` để tính đúng `checkInDate - TODAY`. |
| 2 | `BookingService.java` — hàm `calculateChangeFee` (dòng 201) gọi `booking.setChangeFee(booking.getChangeFee() + fee);`, sau đó `changeCheckInDate` (dòng 328 & 332) gọi `int fee = calculateChangeFee(booking, noticeDays);` rồi lại gọi `booking.setChangeFee(booking.getChangeFee() + fee);` lần nữa. | Tổng phí đổi ngày `change_fee` của đơn bị **cộng hai lần** (`+ 2 × fee`) cho mỗi lần đổi có phí, làm sai lệch số tiền trên đơn so với phí `fee` trả về và bản ghi trong `date_change_logs`. **Ví dụ dữ liệu mẫu:** Đơn `#6` (`roomCharge = 1.650.000`, báo trước 4 ngày, sau khi sửa lỗi 1 thì `fee = 165.000 VND`) khi đổi ngày sẽ bị ghi `booking.changeFee = 330.000 VND` (gấp đôi thực tế; nếu chưa sửa lỗi 1 thì `fee = 412.500` bị cộng thành `825.000 VND`). | Bỏ dòng `booking.setChangeFee(booking.getChangeFee() + fee);` khỏi hàm `calculateChangeFee` (để hàm chỉ tính và trả về `fee`), chỉ cập nhật `booking.setChangeFee(booking.getChangeFee() + fee);` **một lần** trong `changeCheckInDate`. |
| 3 | `BookingRepository.java` (dòng 126) & `BookingService.java` — hàm `changeCheckInDate` (dòng 320–322): dùng `bookingRepository.findByRoomId(booking.getRoom().getId())` để kiểm tra trùng phòng mà không lọc theo `ACTIVE_STATUSES` (`BOOKED`, `CHECKED_IN`). | Các đơn đã `CANCELLED` hoặc `CHECKED_OUT` vốn không còn giữ phòng nhưng vẫn chặn sai yêu cầu đổi ngày hợp lệ bằng lỗi `409 Conflict`. **Ví dụ dữ liệu mẫu:** Đơn `#1` (`Room 101`, `2026-12-18 → 2026-12-20`, `BOOKED`) đổi sang `2026-12-22 → 2026-12-24` bị chặn sai `409` bởi đơn `#11` (`Room 101`, `2026-12-22 → 2026-12-24`, `CANCELLED`); tương tự đơn `#7` (`Room 203`, `BOOKED`) đổi sang `2026-12-28 → 2026-12-30` bị chặn sai `409` bởi đơn `#21` (`Room 203`, `CANCELLED`). | Thay đoạn kiểm tra bằng lời gọi `hasConflict(booking.getRoom().getId(), booking.getId(), newCheckInDate, newCheckOutDate)` vốn truy vấn `findByRoomIdAndStatusIn(roomId, ACTIVE_STATUSES)` (chỉ kiểm tra `BOOKED` và `CHECKED_IN`, bỏ qua chính đơn đang đổi), đồng thời xoá phương thức thừa `findByRoomId`. |

---

## 6. Git, phạm vi sửa và build (mục 4.5)

Dán kết quả `git log --oneline`, `git diff --stat <commit đầu> HEAD`, `git status` và `npm run build` (trong `frontend/`). Ghi 1–2 câu nhận xét: có tệp nào bị sửa ngoài phạm vi không.

```text
=== git log --oneline (trước commit cập nhật submission.md) ===
df380dd fix: enforce strict input type validation for guestName, JSON payloads, and UI filters
4ec4770 docs: update git log and diff stat in submission.md
16737c0 fix(4.1): return clear 400 error message when minNights exceeds max integer value
d4ef78a docs: refresh git log, diff stat, and build output in submission.md
12211d8 fix(4.1): support arbitrary large minNights and auto-clear stale error banner
915c067 docs: complete submission.md with real test evidence and sample-agent.diff review
115d7d7 feat(4.3): add booking cancellation, same-tier room change, and daily report
e801fa7 feat(4.2): add check-in date change with fee calculation and MySQL history
87d7978 feat(4.1): fix date filter, add minNights filter and booking check-in
cb6b908 docs: add agent conventions, functional specification, and execution plan
b375b84 chore: initial commit with unmodified starter-kit

=== git diff --stat b375b84 HEAD (trước commit cập nhật submission.md) ===
 AGENTS.md                                          |  50 +++
 docs/PLAN.md                                       |  71 ++++
 docs/SPEC.md                                       | 200 ++++++++++
 .../java/com/homenest/config/JacksonConfig.java    |  26 ++
 .../com/homenest/controller/BookingController.java |  41 +-
 .../com/homenest/controller/ReportController.java  |  23 ++
 .../java/com/homenest/dto/ChangeDateRequest.java   |   8 +
 .../java/com/homenest/dto/ChangeRoomRequest.java   |   8 +
 .../java/com/homenest/dto/DailyReportResponse.java |  32 ++
 .../homenest/exception/GlobalExceptionHandler.java |  14 +
 .../java/com/homenest/model/DateChangeHistory.java |  54 +++
 .../repository/DateChangeHistoryRepository.java    |   9 +
 .../java/com/homenest/service/BookingService.java  | 257 +++++++++++-
 .../controller/InputValidationWebTest.java         | 163 ++++++++
 .../com/homenest/service/BookingServiceTest.java   | 347 +++++++++++++++++
 homenest-booking/frontend/src/App.jsx              | 431 +++++++++++++++++++--
 homenest-booking/frontend/src/api/bookingsApi.js   |  52 ++-
 homenest-booking/frontend/src/styles.css           |  55 ++-
 submission.md                                      | 248 +++++++++++-
 19 files changed, 2043 insertions(+), 46 deletions(-)

=== git status ===
On branch main
nothing to commit, working tree clean

=== npm run build (trong homenest-booking/frontend/) ===
> homenest-frontend@1.0.0 build
> vite build

vite v5.4.21 building for production...
transforming...
✓ 32 modules transformed.
rendering chunks...
computing gzip size...
dist/index.html                   0.42 kB │ gzip:  0.28 kB
dist/assets/index-BEqnePF1.css    2.26 kB │ gzip:  0.88 kB
dist/assets/index-MCFekbfh.js   156.32 kB │ gzip: 49.70 kB
✓ built in 861ms

Nhận xét phạm vi sửa:
Không có tệp nào bị sửa ngoài phạm vi yêu cầu. Các tệp cấm sửa (sample-agent.diff, homenest-booking/database/init.sql, homenest-booking/.env.example) đều giữ nguyên như commit gốc; toàn bộ thay đổi chỉ nằm trong bộ tài liệu chuẩn bị (AGENTS.md, docs/), mã nguồn Backend/Frontend cho mục 4.1–4.3, unit test và phiếu submission.md; không có .env, backend/build/, backend/.gradle/, frontend/node_modules/ hay frontend/dist/ nào bị commit.
```
