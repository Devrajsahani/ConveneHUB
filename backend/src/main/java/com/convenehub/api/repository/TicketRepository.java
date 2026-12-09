package com.convenehub.api.repository;

import com.convenehub.api.entity.Ticket;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface TicketRepository extends JpaRepository<Ticket, UUID> {
    List<Ticket> findByBookingIdOrderByCreatedAtAsc(UUID bookingId);
    Optional<Ticket> findFirstByBookingIdOrderByCreatedAtAsc(UUID bookingId);
    void deleteByBookingId(UUID bookingId);
}
