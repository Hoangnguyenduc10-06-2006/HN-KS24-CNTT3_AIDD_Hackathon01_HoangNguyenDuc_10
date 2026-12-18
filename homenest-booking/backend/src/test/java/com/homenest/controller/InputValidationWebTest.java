package com.homenest.controller;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.homenest.config.JacksonConfig;
import com.homenest.exception.GlobalExceptionHandler;
import com.homenest.model.Booking;
import com.homenest.model.BookingStatus;
import com.homenest.model.Room;
import com.homenest.model.RoomType;
import com.homenest.repository.BookingRepository;
import com.homenest.repository.DateChangeHistoryRepository;
import com.homenest.repository.RoomRepository;
import com.homenest.service.BookingService;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;

@WebMvcTest(controllers = {BookingController.class, ReportController.class})
@Import({BookingService.class, GlobalExceptionHandler.class, JacksonConfig.class})
class InputValidationWebTest {
  @Autowired private MockMvc mockMvc;

  @MockBean private BookingRepository bookingRepository;
  @MockBean private RoomRepository roomRepository;
  @MockBean private DateChangeHistoryRepository dateChangeHistoryRepository;

  private Room sampleRoom() {
    Room room = new Room();
    room.setId(1L);
    room.setName("Room 101");
    room.setRoomType(RoomType.STANDARD);
    room.setNightlyRate(400000);
    return room;
  }

  @Test
  void createBookingValidatesGuestNameAndStrictJsonTypes() throws Exception {
    Room room = sampleRoom();
    when(roomRepository.findById(1L)).thenReturn(Optional.of(room));
    when(bookingRepository.findByRoomIdAndStatusIn(any(), any())).thenReturn(List.of());
    when(bookingRepository.save(any())).thenAnswer(inv -> {
      Booking b = inv.getArgument(0);
      b.setId(22L);
      return b;
    });

    // Valid Vietnamese name with diacritics -> 201
    mockMvc.perform(post("/api/bookings")
            .contentType(MediaType.APPLICATION_JSON)
            .content("{\"roomId\":1,\"guestName\":\"Hoàng Nguyên Đức\",\"checkInDate\":\"2026-12-26\",\"checkOutDate\":\"2026-12-28\"}"))
        .andExpect(status().isCreated())
        .andExpect(jsonPath("$.booking.guestName").value("Hoàng Nguyên Đức"));

    // Guest name containing digits -> 400
    mockMvc.perform(post("/api/bookings")
            .contentType(MediaType.APPLICATION_JSON)
            .content("{\"roomId\":1,\"guestName\":\"Nguyen Van 123\",\"checkInDate\":\"2026-12-26\",\"checkOutDate\":\"2026-12-28\"}"))
        .andExpect(status().isBadRequest())
        .andExpect(jsonPath("$.error").exists());

    // Guest name all digits -> 400
    mockMvc.perform(post("/api/bookings")
            .contentType(MediaType.APPLICATION_JSON)
            .content("{\"roomId\":1,\"guestName\":\"123456\",\"checkInDate\":\"2026-12-26\",\"checkOutDate\":\"2026-12-28\"}"))
        .andExpect(status().isBadRequest());

    // Guest name special characters -> 400
    mockMvc.perform(post("/api/bookings")
            .contentType(MediaType.APPLICATION_JSON)
            .content("{\"roomId\":1,\"guestName\":\"@!#$%\",\"checkInDate\":\"2026-12-26\",\"checkOutDate\":\"2026-12-28\"}"))
        .andExpect(status().isBadRequest());

    // Guest name > 100 chars -> 400
    String longName = "A".repeat(101);
    mockMvc.perform(post("/api/bookings")
            .contentType(MediaType.APPLICATION_JSON)
            .content("{\"roomId\":1,\"guestName\":\"" + longName + "\",\"checkInDate\":\"2026-12-26\",\"checkOutDate\":\"2026-12-28\"}"))
        .andExpect(status().isBadRequest());

    // JSON wrong types: numeric guestName, boolean guestName, float roomId, negative roomId -> 400
    mockMvc.perform(post("/api/bookings")
            .contentType(MediaType.APPLICATION_JSON)
            .content("{\"roomId\":1,\"guestName\":12345,\"checkInDate\":\"2026-12-26\",\"checkOutDate\":\"2026-12-28\"}"))
        .andExpect(status().isBadRequest());

    mockMvc.perform(post("/api/bookings")
            .contentType(MediaType.APPLICATION_JSON)
            .content("{\"roomId\":1,\"guestName\":true,\"checkInDate\":\"2026-12-26\",\"checkOutDate\":\"2026-12-28\"}"))
        .andExpect(status().isBadRequest());

    mockMvc.perform(post("/api/bookings")
            .contentType(MediaType.APPLICATION_JSON)
            .content("{\"roomId\":1.5,\"guestName\":\"Nguyen Van A\",\"checkInDate\":\"2026-12-26\",\"checkOutDate\":\"2026-12-28\"}"))
        .andExpect(status().isBadRequest());

    mockMvc.perform(post("/api/bookings")
            .contentType(MediaType.APPLICATION_JSON)
            .content("{\"roomId\":-1,\"guestName\":\"Nguyen Van A\",\"checkInDate\":\"2026-12-26\",\"checkOutDate\":\"2026-12-28\"}"))
        .andExpect(status().isBadRequest());
  }

  @Test
  void queryPathAndActionParametersValidateDataTypesStrictly() throws Exception {
    Booking b = new Booking();
    b.setId(1L);
    b.setRoom(sampleRoom());
    b.setGuestName("Nguyen Minh Anh");
    b.setCheckInDate(LocalDate.parse("2026-12-20"));
    b.setCheckOutDate(LocalDate.parse("2026-12-22"));
    b.setStatus(BookingStatus.BOOKED);
    when(bookingRepository.findById(1L)).thenReturn(Optional.of(b));

    // Invalid path variable type -> 400
    mockMvc.perform(post("/api/bookings/abc/check-in"))
        .andExpect(status().isBadRequest())
        .andExpect(jsonPath("$.error").exists());

    // Invalid minNights types & overflow -> 400
    mockMvc.perform(get("/api/bookings?minNights=abc")).andExpect(status().isBadRequest());
    mockMvc.perform(get("/api/bookings?minNights=2.5")).andExpect(status().isBadRequest());
    mockMvc.perform(get("/api/bookings?minNights=0")).andExpect(status().isBadRequest());
    mockMvc.perform(get("/api/bookings?minNights=-3")).andExpect(status().isBadRequest());
    mockMvc.perform(get("/api/bookings?minNights=9999999999"))
        .andExpect(status().isBadRequest())
        .andExpect(jsonPath("$.error").value("minNights is too large (maximum allowed value is 2147483647)"));

    // Invalid status & date -> 400
    mockMvc.perform(get("/api/bookings?status=INVALID")).andExpect(status().isBadRequest());
    mockMvc.perform(get("/api/bookings?date=2026-02-29")).andExpect(status().isBadRequest());
    mockMvc.perform(get("/api/reports/daily?date=not-a-date")).andExpect(status().isBadRequest());
    mockMvc.perform(get("/api/reports/daily")).andExpect(status().isBadRequest());

    // Change-date numeric/boolean instead of string -> 400
    mockMvc.perform(post("/api/bookings/1/change-date")
            .contentType(MediaType.APPLICATION_JSON)
            .content("{\"newCheckInDate\":20261225}"))
        .andExpect(status().isBadRequest());

    // Change-room float/negative newRoomId -> 400
    mockMvc.perform(post("/api/bookings/1/change-room")
            .contentType(MediaType.APPLICATION_JSON)
            .content("{\"newRoomId\":2.5}"))
        .andExpect(status().isBadRequest());

    mockMvc.perform(post("/api/bookings/1/change-room")
            .contentType(MediaType.APPLICATION_JSON)
            .content("{\"newRoomId\":0}"))
        .andExpect(status().isBadRequest());
  }
}
