package com.homenest.service;

import com.homenest.dto.CreateBookingRequest;
import com.homenest.dto.DailyReportResponse;
import com.homenest.exception.ApiException;
import com.homenest.model.Booking;
import com.homenest.model.BookingStatus;
import com.homenest.model.DateChangeHistory;
import com.homenest.model.Room;
import com.homenest.repository.BookingRepository;
import com.homenest.repository.DateChangeHistoryRepository;
import com.homenest.repository.RoomRepository;
import java.math.BigDecimal;
import java.math.BigInteger;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.format.DateTimeParseException;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.Map;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class BookingService {
  public static final int MAX_NIGHTS = 14;
  public static final int MAX_GUEST_NAME_LENGTH = 100;
  public static final int MAX_CHANGE_COUNT = 2;
  public static final int FREE_CHANGE_NOTICE_DAYS = 7;
  public static final int MEDIUM_CHANGE_NOTICE_DAYS = 3;
  private static final String VALID_GUEST_NAME_REGEX = "^[\\p{L}\\s'.-]+$";
  private static final List<BookingStatus> ACTIVE_STATUSES = List.of(BookingStatus.BOOKED, BookingStatus.CHECKED_IN);

  private final BookingRepository bookingRepository;
  private final RoomRepository roomRepository;
  private final DateChangeHistoryRepository dateChangeHistoryRepository;
  private final String configuredToday;

  public BookingService(
      BookingRepository bookingRepository,
      RoomRepository roomRepository,
      DateChangeHistoryRepository dateChangeHistoryRepository,
      @Value("${homenest.today:2026-12-18}") String configuredToday) {
    this.bookingRepository = bookingRepository;
    this.roomRepository = roomRepository;
    this.dateChangeHistoryRepository = dateChangeHistoryRepository;
    this.configuredToday = configuredToday;
  }

  public LocalDate getToday() {
    return LocalDate.parse(configuredToday);
  }

  public LocalDate parseStrictDate(String rawDate, String fieldName) {
    if (rawDate == null || !rawDate.matches("^\\d{4}-\\d{2}-\\d{2}$")) {
      throw new ApiException(HttpStatus.BAD_REQUEST, fieldName + " must be a valid YYYY-MM-DD date");
    }
    try {
      return LocalDate.parse(rawDate);
    } catch (DateTimeParseException ex) {
      throw new ApiException(HttpStatus.BAD_REQUEST, fieldName + " is not a valid calendar date");
    }
  }

  /** A stay covers the nights from check-in up to the night before check-out. Stays overlap when they share a night. */
  public static boolean staysOverlap(LocalDate checkInA, LocalDate checkOutA, LocalDate checkInB, LocalDate checkOutB) {
    return checkInA.isBefore(checkOutB) && checkInB.isBefore(checkOutA);
  }

  public List<Room> listRooms() {
    return roomRepository.findAllByOrderByIdAsc();
  }

  public List<Booking> listBookings(String statusFilter, String minNightsFilter, String dateFilter) {
    BookingStatus status = null;
    if (statusFilter != null && !statusFilter.isEmpty()) {
      try {
        status = BookingStatus.valueOf(statusFilter);
      } catch (IllegalArgumentException ex) {
        throw new ApiException(HttpStatus.BAD_REQUEST, "Invalid status filter");
      }
    }
    Integer minNights = null;
    if (minNightsFilter != null && !minNightsFilter.isEmpty()) {
      if (!minNightsFilter.matches("^\\d+$")) {
        throw new ApiException(HttpStatus.BAD_REQUEST, "minNights must be an integer >= 1");
      }
      BigInteger parsedMinNights = new BigInteger(minNightsFilter);
      if (parsedMinNights.compareTo(BigInteger.ONE) < 0) {
        throw new ApiException(HttpStatus.BAD_REQUEST, "minNights must be an integer >= 1");
      }
      if (parsedMinNights.compareTo(BigInteger.valueOf(Integer.MAX_VALUE)) > 0) {
        throw new ApiException(
            HttpStatus.BAD_REQUEST,
            "minNights is too large (maximum allowed value is " + Integer.MAX_VALUE + ")");
      }
      minNights = parsedMinNights.intValueExact();
    }
    LocalDate date = null;
    if (dateFilter != null && !dateFilter.isEmpty()) {
      date = parseStrictDate(dateFilter, "date");
    }

    List<Booking> bookings = bookingRepository.findAllByOrderByIdAsc();
    if (status != null) {
      final BookingStatus targetStatus = status;
      bookings = bookings.stream().filter(b -> b.getStatus() == targetStatus).toList();
    }
    if (minNights != null) {
      final int targetMinNights = minNights;
      bookings = bookings.stream()
          .filter(b -> ChronoUnit.DAYS.between(b.getCheckInDate(), b.getCheckOutDate()) >= targetMinNights)
          .toList();
    }
    if (date != null) {
      final LocalDate targetDate = date;
      bookings = bookings.stream()
          .filter(b -> !b.getCheckInDate().isAfter(targetDate) && b.getCheckOutDate().isAfter(targetDate))
          .toList();
    }
    return bookings;
  }

  private Booking findBooking(Long bookingId) {
    return bookingRepository.findById(bookingId)
        .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Booking not found"));
  }

  public Map<String, Object> getBookingDetail(Long bookingId) {
    Booking booking = findBooking(bookingId);
    List<DateChangeHistory> history = dateChangeHistoryRepository.findByBookingIdOrderByIdAsc(bookingId);
    return Map.of("booking", booking, "history", history);
  }

  public List<DateChangeHistory> getDateChangeHistory(Long bookingId) {
    findBooking(bookingId);
    return dateChangeHistoryRepository.findByBookingIdOrderByIdAsc(bookingId);
  }

  private int calculateChangeFee(int roomCharge, long noticeDays) {
    if (noticeDays >= FREE_CHANGE_NOTICE_DAYS) {
      return 0;
    }
    BigDecimal rate = noticeDays >= MEDIUM_CHANGE_NOTICE_DAYS
        ? new BigDecimal("0.10")
        : new BigDecimal("0.25");
    return BigDecimal.valueOf(roomCharge)
        .multiply(rate)
        .setScale(0, RoundingMode.HALF_UP)
        .intValueExact();
  }

  private boolean hasConflict(Long roomId, Long ignoredBookingId, LocalDate checkIn, LocalDate checkOut) {
    return bookingRepository.findByRoomIdAndStatusIn(roomId, ACTIVE_STATUSES).stream()
        .filter(other -> ignoredBookingId == null || !other.getId().equals(ignoredBookingId))
        .anyMatch(other -> staysOverlap(checkIn, checkOut, other.getCheckInDate(), other.getCheckOutDate()));
  }

  public Booking createBooking(CreateBookingRequest request) {
    if (request == null || request.getGuestName() == null || request.getGuestName().isBlank()) {
      throw new ApiException(HttpStatus.BAD_REQUEST, "guestName is required");
    }
    String trimmedGuestName = request.getGuestName().trim();
    if (trimmedGuestName.length() > MAX_GUEST_NAME_LENGTH) {
      throw new ApiException(HttpStatus.BAD_REQUEST, "guestName must be at most 100 characters");
    }
    if (!trimmedGuestName.matches(VALID_GUEST_NAME_REGEX) || !trimmedGuestName.matches(".*\\p{L}.*")) {
      throw new ApiException(
          HttpStatus.BAD_REQUEST,
          "guestName must contain only letters and spaces (no numbers or special characters)");
    }
    if (request.getRoomId() == null) {
      throw new ApiException(HttpStatus.BAD_REQUEST, "roomId is required");
    }
    if (request.getRoomId() <= 0) {
      throw new ApiException(HttpStatus.BAD_REQUEST, "roomId must be a positive integer");
    }
    Room room = roomRepository.findById(request.getRoomId())
        .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Room not found"));
    LocalDate checkInDate = parseStrictDate(request.getCheckInDate(), "checkInDate");
    LocalDate checkOutDate = parseStrictDate(request.getCheckOutDate(), "checkOutDate");
    if (checkInDate.isBefore(getToday())) {
      throw new ApiException(HttpStatus.BAD_REQUEST, "checkInDate cannot be in the past");
    }
    if (!checkOutDate.isAfter(checkInDate)) {
      throw new ApiException(HttpStatus.BAD_REQUEST, "checkOutDate must be after checkInDate");
    }
    long nights = ChronoUnit.DAYS.between(checkInDate, checkOutDate);
    if (nights > MAX_NIGHTS) {
      throw new ApiException(HttpStatus.BAD_REQUEST, "A booking lasts at most 14 nights");
    }
    if (hasConflict(room.getId(), null, checkInDate, checkOutDate)) {
      throw new ApiException(HttpStatus.CONFLICT, "Room is already booked for these nights");
    }

    Booking booking = new Booking();
    booking.setRoom(room);
    booking.setGuestName(trimmedGuestName);
    booking.setCheckInDate(checkInDate);
    booking.setCheckOutDate(checkOutDate);
    booking.setNightlyRate(room.getNightlyRate());
    booking.setRoomCharge((int) nights * room.getNightlyRate());
    booking.setStatus(BookingStatus.BOOKED);
    return bookingRepository.save(booking);
  }

  public Booking checkIn(Long bookingId) {
    Booking booking = findBooking(bookingId);
    if (booking.getStatus() != BookingStatus.BOOKED) {
      throw new ApiException(HttpStatus.CONFLICT, "Only BOOKED bookings can be checked in");
    }
    LocalDate today = getToday();
    if (today.isBefore(booking.getCheckInDate()) || !today.isBefore(booking.getCheckOutDate())) {
      throw new ApiException(HttpStatus.CONFLICT, "Check-in is only allowed when checkInDate <= TODAY < checkOutDate");
    }
    booking.setStatus(BookingStatus.CHECKED_IN);
    return bookingRepository.save(booking);
  }

  @Transactional
  public Map<String, Object> changeCheckInDate(Long bookingId, String rawNewCheckInDate) {
    Booking booking = findBooking(bookingId);
    LocalDate newCheckInDate = parseStrictDate(rawNewCheckInDate, "newCheckInDate");
    if (booking.getStatus() != BookingStatus.BOOKED) {
      throw new ApiException(HttpStatus.CONFLICT, "Only BOOKED bookings can change check-in date");
    }
    LocalDate today = getToday();
    LocalDate oldCheckInDate = booking.getCheckInDate();
    if (newCheckInDate.isBefore(today)) {
      throw new ApiException(HttpStatus.BAD_REQUEST, "newCheckInDate cannot be before today");
    }
    if (newCheckInDate.equals(oldCheckInDate)) {
      throw new ApiException(HttpStatus.BAD_REQUEST, "newCheckInDate must be different from current checkInDate");
    }
    if (oldCheckInDate.isBefore(today)) {
      throw new ApiException(HttpStatus.CONFLICT, "Current check-in date has already passed");
    }
    if (booking.getChangeCount() >= MAX_CHANGE_COUNT) {
      throw new ApiException(HttpStatus.CONFLICT, "Maximum number of date changes (2) reached");
    }

    long nights = ChronoUnit.DAYS.between(oldCheckInDate, booking.getCheckOutDate());
    LocalDate newCheckOutDate = newCheckInDate.plusDays(nights);
    if (hasConflict(booking.getRoom().getId(), booking.getId(), newCheckInDate, newCheckOutDate)) {
      throw new ApiException(HttpStatus.CONFLICT, "Room is already booked by another guest for the new nights");
    }

    long noticeDays = ChronoUnit.DAYS.between(today, oldCheckInDate);
    int fee = calculateChangeFee(booking.getRoomCharge(), noticeDays);

    booking.setCheckInDate(newCheckInDate);
    booking.setCheckOutDate(newCheckOutDate);
    booking.setChangeCount(booking.getChangeCount() + 1);
    booking.setChangeFee(booking.getChangeFee() + fee);
    Booking saved = bookingRepository.save(booking);

    DateChangeHistory entry = new DateChangeHistory();
    entry.setBookingId(bookingId);
    entry.setOldCheckInDate(oldCheckInDate);
    entry.setNewCheckInDate(newCheckInDate);
    entry.setNoticeDays((int) noticeDays);
    entry.setFee(fee);
    entry.setChangedDate(today);
    dateChangeHistoryRepository.save(entry);

    List<DateChangeHistory> history = dateChangeHistoryRepository.findByBookingIdOrderByIdAsc(bookingId);
    return Map.of("booking", saved, "fee", fee, "history", history);
  }

  public Map<String, Object> cancelBooking(Long bookingId) {
    Booking booking = findBooking(bookingId);
    if (booking.getStatus() != BookingStatus.BOOKED) {
      throw new ApiException(HttpStatus.CONFLICT, "Only BOOKED bookings can be cancelled");
    }
    LocalDate today = getToday();
    if (booking.getCheckInDate().isBefore(today)) {
      throw new ApiException(HttpStatus.CONFLICT, "Cannot cancel a booking whose check-in date has already passed");
    }

    long noticeDays = ChronoUnit.DAYS.between(today, booking.getCheckInDate());
    long stayNights = ChronoUnit.DAYS.between(booking.getCheckInDate(), booking.getCheckOutDate());
    long penaltyNights;
    if (noticeDays >= FREE_CHANGE_NOTICE_DAYS) {
      penaltyNights = 0;
    } else if (noticeDays >= MEDIUM_CHANGE_NOTICE_DAYS) {
      penaltyNights = 1;
    } else {
      penaltyNights = 2;
    }
    long effectivePenaltyNights = Math.min(penaltyNights, stayNights);
    int cancelFee = (int) (effectivePenaltyNights * booking.getNightlyRate());
    int refundAmount = booking.getRoomCharge() - cancelFee;

    booking.setCancelFee(cancelFee);
    booking.setRefundAmount(refundAmount);
    booking.setStatus(BookingStatus.CANCELLED);
    booking.setCancelledDate(today);
    Booking saved = bookingRepository.save(booking);

    return Map.of("booking", saved, "cancelFee", cancelFee, "refundAmount", refundAmount);
  }

  public Map<String, Object> changeRoom(Long bookingId, Long newRoomId) {
    Booking booking = findBooking(bookingId);
    if (newRoomId == null) {
      throw new ApiException(HttpStatus.BAD_REQUEST, "newRoomId is required");
    }
    if (newRoomId <= 0) {
      throw new ApiException(HttpStatus.BAD_REQUEST, "newRoomId must be a positive integer");
    }
    if (booking.getStatus() != BookingStatus.BOOKED && booking.getStatus() != BookingStatus.CHECKED_IN) {
      throw new ApiException(HttpStatus.CONFLICT, "Only BOOKED or CHECKED_IN bookings can change rooms");
    }
    LocalDate today = getToday();
    if (booking.getStatus() == BookingStatus.BOOKED && booking.getCheckInDate().isBefore(today)) {
      throw new ApiException(HttpStatus.CONFLICT, "Cannot change room after check-in date has passed");
    }
    if (booking.getStatus() == BookingStatus.CHECKED_IN && !today.isBefore(booking.getCheckOutDate())) {
      throw new ApiException(HttpStatus.CONFLICT, "Cannot change room on or after check-out date");
    }
    Room currentRoom = booking.getRoom();
    if (newRoomId.equals(currentRoom.getId())) {
      throw new ApiException(HttpStatus.BAD_REQUEST, "newRoomId must be different from the current room");
    }
    Room targetRoom = roomRepository.findById(newRoomId)
        .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Target room not found"));
    if (targetRoom.getRoomType() != currentRoom.getRoomType()) {
      throw new ApiException(
          HttpStatus.CONFLICT,
          "Target room must be the same room type (" + currentRoom.getRoomType() + ")");
    }
    if (hasConflict(targetRoom.getId(), booking.getId(), booking.getCheckInDate(), booking.getCheckOutDate())) {
      throw new ApiException(HttpStatus.CONFLICT, "Target room is already booked for these nights");
    }

    Long previousRoomId = currentRoom.getId();
    booking.setRoom(targetRoom);
    Booking saved = bookingRepository.save(booking);
    return Map.of("booking", saved, "previousRoomId", previousRoomId, "newRoomId", targetRoom.getId());
  }

  public DailyReportResponse getDailyReport(String rawDate) {
    LocalDate date = parseStrictDate(rawDate, "date");
    int totalRooms = (int) roomRepository.count();
    List<Booking> allBookings = bookingRepository.findAll();

    List<Booking> occupiedBookings = allBookings.stream()
        .filter(b -> b.getStatus() != BookingStatus.CANCELLED
            && !b.getCheckInDate().isAfter(date)
            && b.getCheckOutDate().isAfter(date))
        .toList();

    int occupiedRooms = occupiedBookings.size();
    int occupancyRate = totalRooms == 0
        ? 0
        : BigDecimal.valueOf(occupiedRooms * 100L)
            .divide(BigDecimal.valueOf(totalRooms), 0, RoundingMode.HALF_UP)
            .intValue();
    int roomRevenue = occupiedBookings.stream().mapToInt(Booking::getNightlyRate).sum();
    int cancelFeeRevenue = allBookings.stream()
        .filter(b -> b.getStatus() == BookingStatus.CANCELLED && date.equals(b.getCancelledDate()))
        .mapToInt(Booking::getCancelFee)
        .sum();

    return new DailyReportResponse(
        date.toString(),
        occupiedRooms,
        totalRooms,
        occupancyRate,
        roomRevenue,
        cancelFeeRevenue);
  }
}
