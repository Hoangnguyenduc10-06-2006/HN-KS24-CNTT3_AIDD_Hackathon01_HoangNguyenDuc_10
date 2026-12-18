package com.homenest.repository;

import com.homenest.model.DateChangeHistory;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

public interface DateChangeHistoryRepository extends JpaRepository<DateChangeHistory, Long> {
  List<DateChangeHistory> findByBookingIdOrderByIdAsc(Long bookingId);
}
