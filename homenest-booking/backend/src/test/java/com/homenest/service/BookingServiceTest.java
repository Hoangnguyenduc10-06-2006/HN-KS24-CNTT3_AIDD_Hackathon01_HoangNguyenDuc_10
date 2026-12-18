package com.homenest.service;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;

import com.homenest.dto.DailyReportResponse;
import com.homenest.exception.ApiException;
import com.homenest.model.Booking;
import com.homenest.model.BookingStatus;
import com.homenest.model.DateChangeHistory;
import com.homenest.model.Room;
import com.homenest.model.RoomType;
import com.homenest.repository.BookingRepository;
import com.homenest.repository.DateChangeHistoryRepository;
import com.homenest.repository.RoomRepository;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;

@ExtendWith(MockitoExtension.class)
class BookingServiceTest {
  @Mock private BookingRepository bookingRepository;
  @Mock private RoomRepository roomRepository;
  @Mock private DateChangeHistoryRepository dateChangeHistoryRepository;

  private BookingService bookingService;

  @BeforeEach
  void setUp() {
    bookingService = new BookingService(bookingRepository, roomRepository, dateChangeHistoryRepository, "2026-12-18");
  }

  private Room room(Long id, String name, RoomType type, int rate) {
    Room r = new Room();
    r.setId(id);
    r.setName(name);
    r.setRoomType(type);
    r.setNightlyRate(rate);
    return r;
  }

  private Booking booking(Long id, Room room, String checkIn, String checkOut, BookingStatus status) {
    Booking b = new Booking();
    b.setId(id);
    b.setRoom(room);
    b.setGuestName("Guest " + id);
    b.setCheckInDate(LocalDate.parse(checkIn));
    b.setCheckOutDate(LocalDate.parse(checkOut));
    b.setNightlyRate(room.getNightlyRate());
    int nights = (int) java.time.temporal.ChronoUnit.DAYS.between(b.getCheckInDate(), b.getCheckOutDate());
    b.setRoomCharge(nights * room.getNightlyRate());
    b.setStatus(status);
    return b;
  }

  @Test
  void filterByDateIncludesCheckInDayAndExcludesCheckOutDay() {
    Room r1 = room(1L, "Room 101", RoomType.STANDARD, 400000);
    Room r5 = room(5L, "Room 201", RoomType.DELUXE, 800000);
    Room r6 = room(6L, "Room 202", RoomType.DELUXE, 850000);
    Booking b1 = booking(1L, r1, "2026-12-18", "2026-12-20", BookingStatus.BOOKED);
    Booking b3 = booking(3L, r5, "2026-12-16", "2026-12-19", BookingStatus.CHECKED_IN);
    Booking b4 = booking(4L, r6, "2026-12-17", "2026-12-18", BookingStatus.CHECKED_IN);
    when(bookingRepository.findAllByOrderByIdAsc()).thenReturn(List.of(b1, b3, b4));

    List<Booking> result = bookingService.listBookings(null, null, "2026-12-18");

    assertEquals(List.of(1L, 3L), result.stream().map(Booking::getId).toList());
  }

  @Test
  void filterByMinNightsCombinedWithStatusWorksAndValidatesInput() {
    Room r1 = room(1L, "Room 101", RoomType.STANDARD, 400000);
    Booking b1 = booking(1L, r1, "2026-12-18", "2026-12-20", BookingStatus.BOOKED);
    Booking b6 = booking(6L, r1, "2026-12-22", "2026-12-25", BookingStatus.BOOKED);
    Booking b15 = booking(15L, r1, "2026-12-12", "2026-12-15", BookingStatus.CHECKED_OUT);
    when(bookingRepository.findAllByOrderByIdAsc()).thenReturn(List.of(b1, b6, b15));

    List<Booking> result = bookingService.listBookings("BOOKED", "3", null);
    assertEquals(List.of(6L), result.stream().map(Booking::getId).toList());

    // Overly large integer (> Integer.MAX_VALUE) should return 400 with a clear overflow message
    ApiException tooLarge = assertThrows(ApiException.class, () -> bookingService.listBookings(null, "9999999999", null));
    assertEquals(HttpStatus.BAD_REQUEST, tooLarge.getStatus());
    assertTrue(tooLarge.getMessage().contains("too large"));

    for (String bad : List.of("0", "-1", "2.5", "abc", " 2")) {
      ApiException ex = assertThrows(ApiException.class, () -> bookingService.listBookings(null, bad, null));
      assertEquals(HttpStatus.BAD_REQUEST, ex.getStatus());
    }
  }

  @Test
  void checkInAllowsOnCheckInDateAndLateArrivalAndRejectsInvalidCases() {
    Room r1 = room(1L, "Room 101", RoomType.STANDARD, 400000);
    Booking onDay = booking(1L, r1, "2026-12-18", "2026-12-20", BookingStatus.BOOKED);
    Booking lateArrival = booking(14L, r1, "2026-12-17", "2026-12-19", BookingStatus.BOOKED);
    Booking tooEarly = booking(2L, r1, "2026-12-19", "2026-12-21", BookingStatus.BOOKED);
    Booking onCheckoutDay = booking(40L, r1, "2026-12-16", "2026-12-18", BookingStatus.BOOKED);
    Booking alreadyIn = booking(3L, r1, "2026-12-16", "2026-12-19", BookingStatus.CHECKED_IN);

    when(bookingRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));
    when(bookingRepository.findById(1L)).thenReturn(Optional.of(onDay));
    when(bookingRepository.findById(14L)).thenReturn(Optional.of(lateArrival));
    when(bookingRepository.findById(2L)).thenReturn(Optional.of(tooEarly));
    when(bookingRepository.findById(40L)).thenReturn(Optional.of(onCheckoutDay));
    when(bookingRepository.findById(3L)).thenReturn(Optional.of(alreadyIn));
    when(bookingRepository.findById(999L)).thenReturn(Optional.empty());

    assertEquals(BookingStatus.CHECKED_IN, bookingService.checkIn(1L).getStatus());
    assertEquals(BookingStatus.CHECKED_IN, bookingService.checkIn(14L).getStatus());

    assertEquals(HttpStatus.CONFLICT, assertThrows(ApiException.class, () -> bookingService.checkIn(2L)).getStatus());
    assertEquals(HttpStatus.CONFLICT, assertThrows(ApiException.class, () -> bookingService.checkIn(40L)).getStatus());
    assertEquals(HttpStatus.CONFLICT, assertThrows(ApiException.class, () -> bookingService.checkIn(3L)).getStatus());
    assertEquals(HttpStatus.NOT_FOUND, assertThrows(ApiException.class, () -> bookingService.checkIn(999L)).getStatus());
  }

  @Test
  void changeDateFeeTiersAndSingleAccumulationAndHistorySaved() {
    Room r3 = room(3L, "Room 103", RoomType.STANDARD, 500000);
    Room r4 = room(4L, "Room 104", RoomType.STANDARD, 550000);
    Room r7 = room(7L, "Room 203", RoomType.DELUXE, 900000);

    Booking b5 = booking(5L, r3, "2026-12-27", "2026-12-29", BookingStatus.BOOKED); // 9 days notice -> 0%
    Booking b6 = booking(6L, r4, "2026-12-22", "2026-12-25", BookingStatus.BOOKED); // 4 days notice -> 10% = 165000
    Booking b7 = booking(7L, r7, "2026-12-20", "2026-12-22", BookingStatus.BOOKED); // 2 days notice -> 25% = 450000
    Booking b8 = booking(8L, r7, "2026-12-24", "2026-12-26", BookingStatus.BOOKED); // adjacent to 12-22..12-24

    when(bookingRepository.findById(5L)).thenReturn(Optional.of(b5));
    when(bookingRepository.findById(6L)).thenReturn(Optional.of(b6));
    when(bookingRepository.findById(7L)).thenReturn(Optional.of(b7));
    when(bookingRepository.findByRoomIdAndStatusIn(eq(3L), any())).thenReturn(List.of(b5));
    when(bookingRepository.findByRoomIdAndStatusIn(eq(4L), any())).thenReturn(List.of(b6));
    when(bookingRepository.findByRoomIdAndStatusIn(eq(7L), any())).thenReturn(List.of(b7, b8));
    when(bookingRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));
    when(dateChangeHistoryRepository.findByBookingIdOrderByIdAsc(any())).thenReturn(List.of());

    Map<String, Object> res5 = bookingService.changeCheckInDate(5L, "2026-12-29");
    assertEquals(0, res5.get("fee"));
    assertEquals(0, b5.getChangeFee());
    assertEquals(1, b5.getChangeCount());
    assertEquals(LocalDate.parse("2026-12-31"), b5.getCheckOutDate());

    Map<String, Object> res6 = bookingService.changeCheckInDate(6L, "2026-12-26");
    assertEquals(165000, res6.get("fee"));
    assertEquals(165000, b6.getChangeFee());
    assertEquals(LocalDate.parse("2026-12-29"), b6.getCheckOutDate());

    // b7 moves to 2026-12-22..2026-12-24, touching b8 starting 2026-12-24 -> allowed!
    Map<String, Object> res7 = bookingService.changeCheckInDate(7L, "2026-12-22");
    assertEquals(450000, res7.get("fee"));
    assertEquals(450000, b7.getChangeFee());

    ArgumentCaptor<DateChangeHistory> captor = ArgumentCaptor.forClass(DateChangeHistory.class);
    verify(dateChangeHistoryRepository, times(3)).save(captor.capture());
    assertEquals(9, captor.getAllValues().get(0).getNoticeDays());
    assertEquals(4, captor.getAllValues().get(1).getNoticeDays());
    assertEquals(2, captor.getAllValues().get(2).getNoticeDays());
  }

  @Test
  void changeDateRejectsErrorsAndOverlapAndMaxChangesAndIgnoresCancelled() {
    Room r1 = room(1L, "Room 101", RoomType.STANDARD, 400000);
    Room r7 = room(7L, "Room 203", RoomType.DELUXE, 900000);

    Booking b1 = booking(1L, r1, "2026-12-18", "2026-12-20", BookingStatus.BOOKED);
    Booking b7 = booking(7L, r7, "2026-12-20", "2026-12-22", BookingStatus.BOOKED);
    Booking b8 = booking(8L, r7, "2026-12-24", "2026-12-26", BookingStatus.BOOKED);
    Booking b9 = booking(9L, r1, "2026-12-23", "2026-12-25", BookingStatus.BOOKED);
    b9.setChangeCount(2);
    Booking b14 = booking(14L, r1, "2026-12-17", "2026-12-19", BookingStatus.BOOKED);
    Booking b3 = booking(3L, r1, "2026-12-16", "2026-12-19", BookingStatus.CHECKED_IN);

    when(bookingRepository.findById(1L)).thenReturn(Optional.of(b1));
    when(bookingRepository.findById(7L)).thenReturn(Optional.of(b7));
    when(bookingRepository.findById(9L)).thenReturn(Optional.of(b9));
    when(bookingRepository.findById(14L)).thenReturn(Optional.of(b14));
    when(bookingRepository.findById(3L)).thenReturn(Optional.of(b3));
    when(bookingRepository.findById(999L)).thenReturn(Optional.empty());
    when(bookingRepository.findByRoomIdAndStatusIn(eq(7L), any())).thenReturn(List.of(b7, b8));
    // Active bookings on room 1 only include b1 (cancelled booking #11 is NOT in ACTIVE_STATUSES)
    when(bookingRepository.findByRoomIdAndStatusIn(eq(1L), any())).thenReturn(List.of(b1));
    when(bookingRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));
    when(dateChangeHistoryRepository.findByBookingIdOrderByIdAsc(1L)).thenReturn(List.of());

    // 404
    assertEquals(HttpStatus.NOT_FOUND, assertThrows(ApiException.class, () -> bookingService.changeCheckInDate(999L, "2026-12-25")).getStatus());
    // 400 invalid calendar date, past date, same date
    assertEquals(HttpStatus.BAD_REQUEST, assertThrows(ApiException.class, () -> bookingService.changeCheckInDate(1L, "2026-02-30")).getStatus());
    assertEquals(HttpStatus.BAD_REQUEST, assertThrows(ApiException.class, () -> bookingService.changeCheckInDate(1L, "2026-12-17")).getStatus());
    assertEquals(HttpStatus.BAD_REQUEST, assertThrows(ApiException.class, () -> bookingService.changeCheckInDate(1L, "2026-12-18")).getStatus());
    // 409 wrong status, past check-in, max changes, room overlap
    assertEquals(HttpStatus.CONFLICT, assertThrows(ApiException.class, () -> bookingService.changeCheckInDate(3L, "2026-12-25")).getStatus());
    assertEquals(HttpStatus.CONFLICT, assertThrows(ApiException.class, () -> bookingService.changeCheckInDate(14L, "2026-12-25")).getStatus());
    assertEquals(HttpStatus.CONFLICT, assertThrows(ApiException.class, () -> bookingService.changeCheckInDate(9L, "2026-12-26")).getStatus());
    assertEquals(HttpStatus.CONFLICT, assertThrows(ApiException.class, () -> bookingService.changeCheckInDate(7L, "2026-12-23")).getStatus());

    // Moving b1 to 2026-12-22 succeeds (ignores cancelled booking #11)
    Map<String, Object> res1 = bookingService.changeCheckInDate(1L, "2026-12-22");
    assertEquals(200000, res1.get("fee"));
    assertEquals(LocalDate.parse("2026-12-24"), b1.getCheckOutDate());
  }

  @Test
  void cancelBookingCalculatesPenaltyRefundAndBlocksSubsequentOperations() {
    Room r3 = room(3L, "Room 103", RoomType.STANDARD, 500000);
    Room r4 = room(4L, "Room 104", RoomType.STANDARD, 550000);
    Room r6 = room(6L, "Room 202", RoomType.DELUXE, 850000);
    Room r8 = room(8L, "Room 204", RoomType.DELUXE, 1000000);

    Booking b5 = booking(5L, r3, "2026-12-27", "2026-12-29", BookingStatus.BOOKED); // 9d notice -> 0 penalty
    Booking b6 = booking(6L, r4, "2026-12-22", "2026-12-25", BookingStatus.BOOKED); // 4d notice -> 1 night = 550k
    Booking b12 = booking(12L, r3, "2026-12-20", "2026-12-23", BookingStatus.BOOKED); // 2d notice -> 2 nights = 1M
    b12.setChangeFee(150000); // Prior changeFee must NOT be refunded
    Booking b13 = booking(13L, r6, "2026-12-19", "2026-12-20", BookingStatus.BOOKED); // 1d notice, 1 night -> capped at 1 night = 850k
    Booking b14 = booking(14L, r8, "2026-12-17", "2026-12-19", BookingStatus.BOOKED); // past check-in -> 409
    Booking b3 = booking(3L, r6, "2026-12-16", "2026-12-19", BookingStatus.CHECKED_IN); // wrong status -> 409

    when(bookingRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));
    when(bookingRepository.findById(5L)).thenReturn(Optional.of(b5));
    when(bookingRepository.findById(6L)).thenReturn(Optional.of(b6));
    when(bookingRepository.findById(12L)).thenReturn(Optional.of(b12));
    when(bookingRepository.findById(13L)).thenReturn(Optional.of(b13));
    when(bookingRepository.findById(14L)).thenReturn(Optional.of(b14));
    when(bookingRepository.findById(3L)).thenReturn(Optional.of(b3));
    when(bookingRepository.findById(999L)).thenReturn(Optional.empty());

    Map<String, Object> r5 = bookingService.cancelBooking(5L);
    assertEquals(0, r5.get("cancelFee"));
    assertEquals(1000000, r5.get("refundAmount"));
    assertEquals(BookingStatus.CANCELLED, b5.getStatus());
    assertEquals(LocalDate.parse("2026-12-18"), b5.getCancelledDate());

    Map<String, Object> r6Res = bookingService.cancelBooking(6L);
    assertEquals(550000, r6Res.get("cancelFee"));
    assertEquals(1100000, r6Res.get("refundAmount"));

    Map<String, Object> r12 = bookingService.cancelBooking(12L);
    assertEquals(1000000, r12.get("cancelFee"));
    assertEquals(500000, r12.get("refundAmount"));
    assertEquals(150000, b12.getChangeFee());

    Map<String, Object> r13 = bookingService.cancelBooking(13L);
    assertEquals(850000, r13.get("cancelFee"));
    assertEquals(0, r13.get("refundAmount"));

    // After cancellation, check-in and change-date must fail with 409
    assertEquals(HttpStatus.CONFLICT, assertThrows(ApiException.class, () -> bookingService.checkIn(12L)).getStatus());
    assertEquals(HttpStatus.CONFLICT, assertThrows(ApiException.class, () -> bookingService.changeCheckInDate(12L, "2026-12-26")).getStatus());

    // Invalid cancel requests
    assertEquals(HttpStatus.CONFLICT, assertThrows(ApiException.class, () -> bookingService.cancelBooking(14L)).getStatus());
    assertEquals(HttpStatus.CONFLICT, assertThrows(ApiException.class, () -> bookingService.cancelBooking(3L)).getStatus());
    assertEquals(HttpStatus.NOT_FOUND, assertThrows(ApiException.class, () -> bookingService.cancelBooking(999L)).getStatus());
  }

  @Test
  void changeRoomFollowsSameTierDecisionAndPreservesPriceAndChangeCount() {
    Room r1 = room(1L, "Room 101", RoomType.STANDARD, 400000);
    Room r5 = room(5L, "Room 201", RoomType.DELUXE, 800000);
    Room r6 = room(6L, "Room 202", RoomType.DELUXE, 850000);
    Room r7 = room(7L, "Room 203", RoomType.DELUXE, 900000);

    Booking b3 = booking(3L, r5, "2026-12-16", "2026-12-19", BookingStatus.CHECKED_IN);
    Booking b4 = booking(4L, r6, "2026-12-17", "2026-12-18", BookingStatus.CHECKED_IN);
    Booking b10 = booking(10L, r7, "2026-12-15", "2026-12-17", BookingStatus.CHECKED_OUT);

    when(bookingRepository.findById(3L)).thenReturn(Optional.of(b3));
    when(bookingRepository.findById(10L)).thenReturn(Optional.of(b10));
    when(roomRepository.findById(1L)).thenReturn(Optional.of(r1));
    when(roomRepository.findById(6L)).thenReturn(Optional.of(r6));
    when(roomRepository.findById(7L)).thenReturn(Optional.of(r7));
    when(roomRepository.findById(999L)).thenReturn(Optional.empty());
    when(bookingRepository.findByRoomIdAndStatusIn(eq(6L), any())).thenReturn(List.of(b4));
    when(bookingRepository.findByRoomIdAndStatusIn(eq(7L), any())).thenReturn(List.of());
    when(bookingRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));

    // Different room type -> 409
    assertEquals(HttpStatus.CONFLICT, assertThrows(ApiException.class, () -> bookingService.changeRoom(3L, 1L)).getStatus());
    // Overlapping booking in target room -> 409
    assertEquals(HttpStatus.CONFLICT, assertThrows(ApiException.class, () -> bookingService.changeRoom(3L, 6L)).getStatus());
    // Same room -> 400
    assertEquals(HttpStatus.BAD_REQUEST, assertThrows(ApiException.class, () -> bookingService.changeRoom(3L, 5L)).getStatus());
    // Missing room -> 404
    assertEquals(HttpStatus.NOT_FOUND, assertThrows(ApiException.class, () -> bookingService.changeRoom(3L, 999L)).getStatus());
    // Checked-out booking -> 409
    assertEquals(HttpStatus.CONFLICT, assertThrows(ApiException.class, () -> bookingService.changeRoom(10L, 6L)).getStatus());

    // Valid same-tier switch: preserves original nightlyRate, roomCharge, and changeCount
    Map<String, Object> res = bookingService.changeRoom(3L, 7L);
    assertEquals(5L, res.get("previousRoomId"));
    assertEquals(7L, res.get("newRoomId"));
    assertEquals(7L, b3.getRoom().getId());
    assertEquals(800000, b3.getNightlyRate());
    assertEquals(2400000, b3.getRoomCharge());
    assertEquals(0, b3.getChangeCount());
  }

  @Test
  void dailyReportComputesOccupancyHalfUpRevenueAndCancelFees() {
    Room r1 = room(1L, "Room 101", RoomType.STANDARD, 400000);
    Room r5 = room(5L, "Room 201", RoomType.DELUXE, 800000);
    Room r6 = room(6L, "Room 202", RoomType.DELUXE, 850000);
    Room r8 = room(8L, "Room 204", RoomType.DELUXE, 1000000);

    Booking b1 = booking(1L, r1, "2026-12-18", "2026-12-20", BookingStatus.BOOKED);
    Booking b3 = booking(3L, r5, "2026-12-16", "2026-12-19", BookingStatus.CHECKED_IN);
    Booking b4 = booking(4L, r6, "2026-12-17", "2026-12-18", BookingStatus.CHECKED_IN);
    Booking b14 = booking(14L, r8, "2026-12-17", "2026-12-19", BookingStatus.BOOKED);
    Booking b11 = booking(11L, r1, "2026-12-22", "2026-12-24", BookingStatus.CANCELLED);
    b11.setCancelFee(400000);
    b11.setCancelledDate(LocalDate.parse("2026-12-16"));
    Booking b19 = booking(19L, r6, "2026-12-14", "2026-12-17", BookingStatus.CANCELLED);
    b19.setCancelFee(850000);
    b19.setCancelledDate(LocalDate.parse("2026-12-10"));

    when(roomRepository.count()).thenReturn(8L);
    when(bookingRepository.findAll()).thenReturn(List.of(b1, b3, b4, b14, b11, b19));

    DailyReportResponse rep18 = bookingService.getDailyReport("2026-12-18");
    assertEquals(3, rep18.getOccupiedRooms());
    assertEquals(8, rep18.getTotalRooms());
    assertEquals(38, rep18.getOccupancyRate());
    assertEquals(2200000, rep18.getRoomRevenue());
    assertEquals(0, rep18.getCancelFeeRevenue());

    DailyReportResponse rep16 = bookingService.getDailyReport("2026-12-16");
    assertEquals(1, rep16.getOccupiedRooms());
    assertEquals(13, rep16.getOccupancyRate()); // 12.5% -> 13% HALF_UP
    assertEquals(800000, rep16.getRoomRevenue());
    assertEquals(400000, rep16.getCancelFeeRevenue());

    assertEquals(HttpStatus.BAD_REQUEST, assertThrows(ApiException.class, () -> bookingService.getDailyReport(null)).getStatus());
    assertEquals(HttpStatus.BAD_REQUEST, assertThrows(ApiException.class, () -> bookingService.getDailyReport("2026-02-30")).getStatus());
  }
}
