package com.example.showspot.repositories;

import com.example.showspot.models.Booking;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.*;
import java.util.Optional;
import com.example.showspot.models.enums.BookingStatus;

public interface BookingRepository extends JpaRepository<Booking, Long> {
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    java.util.List<Booking> findTop100ByBookingStatusAndExpiresAtBeforeOrderById(
            BookingStatus status, java.time.Instant now);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select b from Booking b where b.id = :id and b.bookedBy.id = :userId")
    Optional<Booking> findForUpdate(Long id, Long userId);
}
