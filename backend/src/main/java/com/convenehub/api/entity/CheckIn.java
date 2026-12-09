package com.convenehub.api.entity;

import jakarta.persistence.*;
import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "check_ins")
public class CheckIn {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @Column(name = "ticket_id", nullable = false, unique = true)
    private UUID ticketId;

    @Column(name = "event_id", nullable = false)
    private UUID eventId;

    @Column(name = "booking_id", nullable = false)
    private UUID bookingId;

    @Column(name = "attendee_id", nullable = false)
    private UUID attendeeId;

    @Column(name = "scanned_by", nullable = false)
    private UUID scannedBy;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 16)
    private CheckInMethod method;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @PrePersist
    void onCreate() {
        this.createdAt = Instant.now();
    }

    public UUID getId() { return id; }
    public void setId(UUID id) { this.id = id; }

    public UUID getTicketId() { return ticketId; }
    public void setTicketId(UUID ticketId) { this.ticketId = ticketId; }

    public UUID getEventId() { return eventId; }
    public void setEventId(UUID eventId) { this.eventId = eventId; }

    public UUID getBookingId() { return bookingId; }
    public void setBookingId(UUID bookingId) { this.bookingId = bookingId; }

    public UUID getAttendeeId() { return attendeeId; }
    public void setAttendeeId(UUID attendeeId) { this.attendeeId = attendeeId; }

    public UUID getScannedBy() { return scannedBy; }
    public void setScannedBy(UUID scannedBy) { this.scannedBy = scannedBy; }

    public CheckInMethod getMethod() { return method; }
    public void setMethod(CheckInMethod method) { this.method = method; }

    public Instant getCreatedAt() { return createdAt; }
}
