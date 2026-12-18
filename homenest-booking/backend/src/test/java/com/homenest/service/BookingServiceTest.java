package com.homenest.service;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

import com.homenest.exception.ApiException;
import com.homenest.model.Booking;
import com.homenest.model.BookingStatus;
import com.homenest.model.Room;
import com.homenest.model.RoomType;
import com.homenest.repository.BookingRepository;
import com.homenest.repository.RoomRepository;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;

@ExtendWith(MockitoExtension.class)
class BookingServiceTest {
  @Mock private BookingRepository bookingRepository;
  @Mock private RoomRepository roomRepository;

  private BookingService bookingService;

  @BeforeEach
  void setUp() {
    bookingService = new BookingService(bookingRepository, roomRepository, "2026-12-18");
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
    Booking b1 = booking(1L, r1, "2026-12-18", "2026-12-20", BookingStatus.BOOKED); // 2 nights
    Booking b6 = booking(6L, r1, "2026-12-22", "2026-12-25", BookingStatus.BOOKED); // 3 nights
    Booking b15 = booking(15L, r1, "2026-12-12", "2026-12-15", BookingStatus.CHECKED_OUT); // 3 nights
    when(bookingRepository.findAllByOrderByIdAsc()).thenReturn(List.of(b1, b6, b15));

    List<Booking> result = bookingService.listBookings("BOOKED", "3", null);
    assertEquals(List.of(6L), result.stream().map(Booking::getId).toList());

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
}
