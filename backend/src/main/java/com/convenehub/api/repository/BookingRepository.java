package com.convenehub.api.repository;

import com.convenehub.api.entity.Booking;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.UUID;

public interface BookingRepository extends JpaRepository<Booking, UUID> {
    List<Booking> findByAttendeeIdOrderByCreatedAtDesc(UUID attendeeId);
    boolean existsByBookingCode(String bookingCode);
}
