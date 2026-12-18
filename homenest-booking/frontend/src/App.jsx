import { useEffect, useState } from "react";
import {
  changeBookingDate,
  checkInBooking,
  createBooking,
  fetchBookingDetail,
  fetchBookings,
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

  const [changeDateModal, setChangeDateModal] = useState(null);
  const [newCheckInDate, setNewCheckInDate] = useState("");
  const [historyModal, setHistoryModal] = useState(null);

  async function refreshList(nextFilters = filters) {
    try {
      const [healthData, bookingsData] = await Promise.all([fetchHealth(), fetchBookings(nextFilters)]);
      setToday(healthData.today);
      setBookings(bookingsData.bookings);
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

  return (
    <div>
      <h1>HomeNest</h1>
      <div className="meta">Quản lý đặt phòng homestay · Ngày hệ thống: {today}</div>

      {banner && <div className={`banner ${banner.type}`}>{banner.text}</div>}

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
        <table>
          <thead>
            <tr>
              <th>ID</th>
              <th>Phòng</th>
              <th>Khách</th>
              <th>Nhận → Trả</th>
              <th>Số đêm</th>
              <th>Tiền phòng</th>
              <th>Phí đổi</th>
              <th>Trạng thái</th>
              <th>Thao tác</th>
            </tr>
          </thead>
          <tbody>
            {bookings.map((booking) => (
              <tr key={booking.id}>
                <td>{booking.id}</td>
                <td>{booking.room?.name}</td>
                <td>{booking.guestName}</td>
                <td>{booking.checkInDate} → {booking.checkOutDate}</td>
                <td>{countNights(booking.checkInDate, booking.checkOutDate)}</td>
                <td>{money(booking.roomCharge)}</td>
                <td>
                  {money(booking.changeFee)}
                  {booking.changeCount > 0 ? ` (${booking.changeCount} lần)` : ""}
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
                    </>
                  )}
                  <button type="button" className="small outline" onClick={() => openHistory(booking)}>
                    Lịch sử ({booking.changeCount})
                  </button>
                </td>
              </tr>
            ))}
          </tbody>
        </table>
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
    </div>
  );
}
