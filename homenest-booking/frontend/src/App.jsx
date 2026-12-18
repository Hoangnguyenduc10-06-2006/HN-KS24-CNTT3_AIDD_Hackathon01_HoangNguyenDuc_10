import { useEffect, useState } from "react";
import {
  cancelBooking,
  changeBookingDate,
  changeBookingRoom,
  checkInBooking,
  createBooking,
  fetchBookingDetail,
  fetchBookings,
  fetchDailyReport,
  fetchHealth,
  fetchRooms,
} from "./api/bookingsApi";

const INITIAL_FORM = {
  roomId: "1",
  guestName: "",
  checkInDate: "2026-12-26",
  checkOutDate: "2026-12-27",
};

const STATUS_LABELS = {
  BOOKED: "Đã đặt",
  CHECKED_IN: "Đang ở",
  CHECKED_OUT: "Đã trả phòng",
  CANCELLED: "Đã huỷ",
};

const ROOM_TYPE_LABELS = {
  STANDARD: "Tiêu chuẩn",
  DELUXE: "Cao cấp",
};

const money = (value) => `${Number(value || 0).toLocaleString("vi-VN")} VND`;

const countNights = (checkInDate, checkOutDate) => {
  if (!checkInDate || !checkOutDate) return 0;
  const start = new Date(`${checkInDate}T00:00:00Z`);
  const end = new Date(`${checkOutDate}T00:00:00Z`);
  return Math.round((end - start) / 86400000);
};

export default function App() {
  const [today, setToday] = useState("...");
  const [rooms, setRooms] = useState([]);
  const [bookings, setBookings] = useState([]);
  const [form, setForm] = useState(INITIAL_FORM);
  const [filters, setFilters] = useState({ status: "", date: "", minNights: "" });
  const [banner, setBanner] = useState(null);

  const [reportDate, setReportDate] = useState("");
  const [report, setReport] = useState(null);

  const [changeDateModal, setChangeDateModal] = useState(null);
  const [newCheckInDate, setNewCheckInDate] = useState("");
  const [historyModal, setHistoryModal] = useState(null);
  const [cancelModal, setCancelModal] = useState(null);
  const [changeRoomModal, setChangeRoomModal] = useState(null);
  const [newRoomId, setNewRoomId] = useState("");

  async function loadReport(targetDate) {
    if (!targetDate) return;
    try {
      const data = await fetchDailyReport(targetDate);
      setReport(data);
      setBanner((prev) => (prev?.type === "err" ? null : prev));
    } catch (err) {
      setBanner({ type: "err", text: err.message });
    }
  }

  async function refreshList(nextFilters = filters, nextReportDate = reportDate) {
    try {
      const [healthData, bookingsData] = await Promise.all([fetchHealth(), fetchBookings(nextFilters)]);
      setToday(healthData.today);
      setBookings(bookingsData.bookings);
      const effectiveReportDate = nextReportDate || healthData.today;
      if (!nextReportDate) {
        setReportDate(effectiveReportDate);
      }
      const reportData = await fetchDailyReport(effectiveReportDate);
      setReport(reportData);
      setBanner((prev) => (prev?.type === "err" ? null : prev));
    } catch (err) {
      setBanner({ type: "err", text: err.message });
    }
  }

  useEffect(() => {
    refreshList();
    fetchRooms()
      .then((data) => setRooms(data.rooms))
      .catch((err) => setBanner({ type: "err", text: err.message }));
  }, []);

  async function handleCreate(event) {
    event.preventDefault();
    try {
      const data = await createBooking({ ...form, roomId: Number(form.roomId) });
      setBanner({ type: "ok", text: `Đã tạo đơn #${data.booking.id}` });
      setForm(INITIAL_FORM);
      await refreshList();
    } catch (err) {
      setBanner({ type: "err", text: err.message });
    }
  }

  async function handleCheckIn(booking) {
    try {
      const data = await checkInBooking(booking.id);
      setBanner({ type: "ok", text: `Đã nhận phòng đơn #${data.booking.id} (${data.booking.guestName})` });
      await refreshList();
    } catch (err) {
      setBanner({ type: "err", text: err.message });
    }
  }

  function openChangeDate(booking) {
    setChangeDateModal(booking);
    setNewCheckInDate(booking.checkInDate);
  }

  async function handleChangeDateSubmit(event) {
    event.preventDefault();
    if (!changeDateModal) return;
    try {
      const data = await changeBookingDate(changeDateModal.id, newCheckInDate);
      setBanner({
        type: "ok",
        text: `Đã đổi ngày đơn #${data.booking.id} sang ${data.booking.checkInDate} → ${data.booking.checkOutDate}. Phí lần đổi: ${money(data.fee)} (Tổng phí đổi: ${money(data.booking.changeFee)})`,
      });
      setChangeDateModal(null);
      setHistoryModal({ booking: data.booking, history: data.history });
      await refreshList();
    } catch (err) {
      setBanner({ type: "err", text: err.message });
    }
  }

  async function openHistory(booking) {
    try {
      const data = await fetchBookingDetail(booking.id);
      setHistoryModal({ booking: data.booking, history: data.history });
    } catch (err) {
      setBanner({ type: "err", text: err.message });
    }
  }

  async function handleConfirmCancel() {
    if (!cancelModal) return;
    try {
      const data = await cancelBooking(cancelModal.id);
      setBanner({
        type: "ok",
        text: `Đã huỷ đơn #${data.booking.id}. Phí phạt huỷ: ${money(data.cancelFee)}, Hoàn lại: ${money(data.refundAmount)}`,
      });
      setCancelModal(null);
      await refreshList();
    } catch (err) {
      setBanner({ type: "err", text: err.message });
    }
  }

  function openChangeRoom(booking) {
    setChangeRoomModal(booking);
    const sameTierCandidate = rooms.find(
      (r) => r.roomType === booking.room?.roomType && r.id !== booking.room?.id
    );
    setNewRoomId(sameTierCandidate ? String(sameTierCandidate.id) : "");
  }

  async function handleChangeRoomSubmit(event) {
    event.preventDefault();
    if (!changeRoomModal) return;
    try {
      const data = await changeBookingRoom(changeRoomModal.id, Number(newRoomId));
      setBanner({
        type: "ok",
        text: `Đã đổi phòng đơn #${data.booking.id} sang ${data.booking.room?.name} (giữ nguyên giá ${money(data.booking.nightlyRate)}/đêm, không tính vào số lần đổi ngày)`,
      });
      setChangeRoomModal(null);
      await refreshList();
    } catch (err) {
      setBanner({ type: "err", text: err.message });
    }
  }

  function changeFilter(field, value) {
    const next = { ...filters, [field]: value };
    setFilters(next);
    refreshList(next);
  }

  function clearFilters() {
    const reset = { status: "", date: "", minNights: "" };
    setFilters(reset);
    refreshList(reset);
  }

  function handleReportDateChange(nextDate) {
    setReportDate(nextDate);
    if (nextDate) {
      loadReport(nextDate);
    }
  }

  return (
    <div>
      <h1>HomeNest</h1>
      <div className="meta">Quản lý đặt phòng homestay · Ngày hệ thống: {today}</div>

      {banner && <div className={`banner ${banner.type}`}>{banner.text}</div>}

      <div className="card">
        <div className="report-header">
          <h3>Báo cáo theo ngày</h3>
          <div className="report-controls">
            <label>
              Ngày báo cáo{" "}
              <input
                type="date"
                value={reportDate}
                onChange={(e) => handleReportDateChange(e.target.value)}
              />
            </label>
            <button type="button" className="secondary" onClick={() => loadReport(reportDate)}>
              Xem báo cáo
            </button>
          </div>
        </div>
        {report && (
          <div className="report-grid">
            <div className="stat-box">
              <div className="stat-label">Phòng có khách đêm {report.date}</div>
              <div className="stat-value">
                {report.occupiedRooms} / {report.totalRooms}
              </div>
            </div>
            <div className="stat-box">
              <div className="stat-label">Công suất phòng</div>
              <div className="stat-value">{report.occupancyRate}%</div>
            </div>
            <div className="stat-box">
              <div className="stat-label">Doanh thu phòng</div>
              <div className="stat-value">{money(report.roomRevenue)}</div>
            </div>
            <div className="stat-box">
              <div className="stat-label">Tiền phạt huỷ ngày {report.date}</div>
              <div className="stat-value">{money(report.cancelFeeRevenue)}</div>
            </div>
          </div>
        )}
      </div>

      <div className="card">
        <h3>Tạo đơn đặt phòng</h3>
        <form className="form-grid" onSubmit={handleCreate}>
          <select value={form.roomId} onChange={(e) => setForm({ ...form, roomId: e.target.value })}>
            {rooms.map((room) => (
              <option key={room.id} value={room.id}>
                {room.name} - {ROOM_TYPE_LABELS[room.roomType]} ({money(room.nightlyRate)}/đêm)
              </option>
            ))}
          </select>
          <input
            placeholder="Tên khách"
            value={form.guestName}
            onChange={(e) => setForm({ ...form, guestName: e.target.value })}
          />
          <span />
          <label>
            Nhận phòng <input type="date" value={form.checkInDate} onChange={(e) => setForm({ ...form, checkInDate: e.target.value })} />
          </label>
          <label>
            Trả phòng <input type="date" value={form.checkOutDate} onChange={(e) => setForm({ ...form, checkOutDate: e.target.value })} />
          </label>
          <button type="submit">Tạo đơn</button>
        </form>
      </div>

      <div className="card">
        <div className="filter-row">
          <select value={filters.status} onChange={(e) => changeFilter("status", e.target.value)}>
            <option value="">Tất cả trạng thái</option>
            {Object.entries(STATUS_LABELS).map(([value, label]) => (
              <option key={value} value={value}>{label}</option>
            ))}
          </select>
          <label>
            Có khách ở đêm <input type="date" value={filters.date} onChange={(e) => changeFilter("date", e.target.value)} />
          </label>
          <label>
            Số đêm tối thiểu{" "}
            <input
              type="number"
              min="1"
              step="1"
              placeholder="VD: 2"
              value={filters.minNights}
              onChange={(e) => changeFilter("minNights", e.target.value)}
              style={{ width: "90px" }}
            />
          </label>
          {(filters.status || filters.date || filters.minNights) && (
            <button type="button" className="secondary" onClick={clearFilters}>
              Xoá lọc
            </button>
          )}
        </div>
        <div className="table-wrap">
          <table>
            <thead>
              <tr>
                <th>ID</th>
                <th>Phòng</th>
                <th>Khách</th>
                <th>Nhận → Trả</th>
                <th>Đêm</th>
                <th>Tiền phòng</th>
                <th>Phí đổi</th>
                <th>Phạt huỷ / Hoàn</th>
                <th>Trạng thái</th>
                <th>Thao tác</th>
              </tr>
            </thead>
            <tbody>
              {bookings.length === 0 ? (
                <tr>
                  <td colSpan={10} className="empty-row">
                    Không có đơn đặt phòng nào phù hợp bộ lọc.
                  </td>
                </tr>
              ) : (
                bookings.map((booking) => (
                <tr key={booking.id}>
                  <td>{booking.id}</td>
                  <td>
                    {booking.room?.name}
                    <div className="sub-meta">{ROOM_TYPE_LABELS[booking.room?.roomType]}</div>
                  </td>
                  <td>{booking.guestName}</td>
                  <td>{booking.checkInDate} → {booking.checkOutDate}</td>
                  <td>{countNights(booking.checkInDate, booking.checkOutDate)}</td>
                  <td>{money(booking.roomCharge)}</td>
                  <td>
                    {money(booking.changeFee)}
                    {booking.changeCount > 0 ? <div className="sub-meta">{booking.changeCount} lần</div> : null}
                  </td>
                  <td>
                    {booking.status === "CANCELLED" ? (
                      <div>
                        <div>Phạt: {money(booking.cancelFee)}</div>
                        <div className="sub-meta">Hoàn: {money(booking.refundAmount)}</div>
                      </div>
                    ) : (
                      "—"
                    )}
                  </td>
                  <td>{STATUS_LABELS[booking.status] || booking.status}</td>
                  <td className="actions-cell">
                    {booking.status === "BOOKED" && (
                      <>
                        <button type="button" className="small" onClick={() => handleCheckIn(booking)}>
                          Nhận phòng
                        </button>
                        <button type="button" className="small secondary" onClick={() => openChangeDate(booking)}>
                          Đổi ngày
                        </button>
                        <button type="button" className="small danger" onClick={() => setCancelModal(booking)}>
                          Huỷ đơn
                        </button>
                      </>
                    )}
                    {(booking.status === "BOOKED" || booking.status === "CHECKED_IN") && (
                      <button type="button" className="small secondary" onClick={() => openChangeRoom(booking)}>
                        Đổi phòng
                      </button>
                    )}
                    <button type="button" className="small outline" onClick={() => openHistory(booking)}>
                      Lịch sử ({booking.changeCount})
                    </button>
                  </td>
                </tr>
                ))
              )}
            </tbody>
          </table>
        </div>
      </div>

      {changeDateModal && (
        <div className="modal-backdrop" onClick={() => setChangeDateModal(null)}>
          <div className="modal" onClick={(e) => e.stopPropagation()}>
            <h3>Đổi ngày nhận phòng — Đơn #{changeDateModal.id}</h3>
            <p className="meta">
              {changeDateModal.room?.name} · {changeDateModal.guestName} · Hiện tại: {changeDateModal.checkInDate} →{" "}
              {changeDateModal.checkOutDate} ({countNights(changeDateModal.checkInDate, changeDateModal.checkOutDate)}{" "}
              đêm, đã đổi {changeDateModal.changeCount}/2 lần)
            </p>
            <form onSubmit={handleChangeDateSubmit} className="modal-form">
              <label>
                Ngày nhận phòng mới{" "}
                <input
                  type="date"
                  value={newCheckInDate}
                  onChange={(e) => setNewCheckInDate(e.target.value)}
                  required
                />
              </label>
              <div className="modal-actions">
                <button type="submit">Xác nhận đổi ngày</button>
                <button type="button" className="secondary" onClick={() => setChangeDateModal(null)}>
                  Đóng
                </button>
              </div>
            </form>
          </div>
        </div>
      )}

      {historyModal && (
        <div className="modal-backdrop" onClick={() => setHistoryModal(null)}>
          <div className="modal" onClick={(e) => e.stopPropagation()}>
            <h3>Lịch sử đổi ngày — Đơn #{historyModal.booking.id}</h3>
            <p className="meta">
              {historyModal.booking.room?.name} · {historyModal.booking.guestName} · Tổng lần đổi:{" "}
              {historyModal.booking.changeCount} · Tổng phí đổi: {money(historyModal.booking.changeFee)}
            </p>
            {historyModal.history.length === 0 ? (
              <p className="meta">Chưa có bản ghi lịch sử đổi ngày nào được lưu trong hệ thống.</p>
            ) : (
              <table>
                <thead>
                  <tr>
                    <th>Lần</th>
                    <th>Ngày nhận cũ</th>
                    <th>Ngày nhận mới</th>
                    <th>Báo trước (ngày)</th>
                    <th>Phí đổi</th>
                    <th>Ngày thực hiện</th>
                  </tr>
                </thead>
                <tbody>
                  {historyModal.history.map((item, idx) => (
                    <tr key={item.id}>
                      <td>{idx + 1}</td>
                      <td>{item.oldCheckInDate}</td>
                      <td>{item.newCheckInDate}</td>
                      <td>{item.noticeDays}</td>
                      <td>{money(item.fee)}</td>
                      <td>{item.changedDate}</td>
                    </tr>
                  ))}
                </tbody>
              </table>
            )}
            <div className="modal-actions">
              <button type="button" className="secondary" onClick={() => setHistoryModal(null)}>
                Đóng
              </button>
            </div>
          </div>
        </div>
      )}

      {cancelModal && (
        <div className="modal-backdrop" onClick={() => setCancelModal(null)}>
          <div className="modal" onClick={(e) => e.stopPropagation()}>
            <h3>Xác nhận huỷ đơn #{cancelModal.id}</h3>
            <p className="meta">
              Khách: {cancelModal.guestName} · {cancelModal.room?.name} · Kỳ ở: {cancelModal.checkInDate} →{" "}
              {cancelModal.checkOutDate} · Tiền phòng: {money(cancelModal.roomCharge)}
            </p>
            <p className="meta">
              Phí phạt huỷ tính theo số ngày báo trước (0 / 1 / 2 đêm, tối đa bằng số đêm ở). Phí đổi ngày đã thu không hoàn lại.
            </p>
            <div className="modal-actions">
              <button type="button" className="danger" onClick={handleConfirmCancel}>
                Xác nhận huỷ đơn
              </button>
              <button type="button" className="secondary" onClick={() => setCancelModal(null)}>
                Quay lại
              </button>
            </div>
          </div>
        </div>
      )}

      {changeRoomModal && (
        <div className="modal-backdrop" onClick={() => setChangeRoomModal(null)}>
          <div className="modal" onClick={(e) => e.stopPropagation()}>
            <h3>Đổi phòng cùng hạng — Đơn #{changeRoomModal.id}</h3>
            <p className="meta">
              Phòng hiện tại: {changeRoomModal.room?.name} ({ROOM_TYPE_LABELS[changeRoomModal.room?.roomType]}) · Kỳ ở:{" "}
              {changeRoomModal.checkInDate} → {changeRoomModal.checkOutDate}. Giữ nguyên giá phòng ban đầu và không tính vào số lần đổi ngày.
            </p>
            <form onSubmit={handleChangeRoomSubmit} className="modal-form">
              <label>
                Chọn phòng mới{" "}
                <select value={newRoomId} onChange={(e) => setNewRoomId(e.target.value)} required>
                  <option value="">-- Chọn phòng --</option>
                  {rooms
                    .filter((room) => room.id !== changeRoomModal.room?.id)
                    .map((room) => (
                      <option key={room.id} value={room.id}>
                        {room.name} - {ROOM_TYPE_LABELS[room.roomType]} ({money(room.nightlyRate)}/đêm)
                        {room.roomType === changeRoomModal.room?.roomType ? " [Cùng hạng]" : " [Khác hạng]"}
                      </option>
                    ))}
                </select>
              </label>
              <div className="modal-actions">
                <button type="submit">Xác nhận đổi phòng</button>
                <button type="button" className="secondary" onClick={() => setChangeRoomModal(null)}>
                  Đóng
                </button>
              </div>
            </form>
          </div>
        </div>
      )}
    </div>
  );
}
