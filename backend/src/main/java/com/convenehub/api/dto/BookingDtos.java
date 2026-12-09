package com.convenehub.api.dto;

import com.convenehub.api.entity.Booking;
import com.convenehub.api.entity.BookingStatus;
import com.convenehub.api.entity.Event;
import com.convenehub.api.entity.Ticket;
import com.fasterxml.jackson.annotation.JsonAlias;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

public final class BookingDtos {

    private BookingDtos() {}

    public record CreateBookingRequest(
            @NotNull @JsonAlias("event_id") UUID eventId,
            String tierName,
            @NotNull @Min(1) @Max(10) @JsonAlias("tickets_count") Integer ticketsCount
    ) {}

    public record BookingEventSummary(
            UUID event_id,
            String title,
            String description,
            String venue_name,
            String venue_address,
            String city,
            Instant date_time,
            String event_image,
            String status,
            String entry_instructions,
            BigDecimal ticket_price
    ) {
        public static BookingEventSummary from(Event event) {
            if (event == null) return null;
            BigDecimal firstTierPrice = event.getTicketTiers().isEmpty()
                    ? BigDecimal.ZERO
                    : event.getTicketTiers().get(0).getPrice();
            return new BookingEventSummary(
                    event.getId(),
                    event.getTitle(),
                    event.getDescription() != null ? event.getDescription() : "",
                    event.getVenue(),
                    event.getVenue(),
                    event.getCity() != null ? event.getCity() : "",
                    event.getDateTime(),
                    event.getEventImage() != null ? event.getEventImage() : "",
                    event.getStatus().name(),
                    event.getEntryInstructions() != null ? event.getEntryInstructions() : "",
                    firstTierPrice
            );
        }
    }

    public record BookingResponse(
            UUID booking_id,
            UUID event_id,
            UUID user_id,
            String tier_name,
            String booking_code,
            BookingStatus booking_status,
            int tickets_count,
            BigDecimal total_amount,
            Instant booked_at,
            boolean payment_required,
            String payment_status,
            boolean checked_in,
            BookingEventSummary event
    ) {
        public static BookingResponse from(Booking booking, Event event) {
            return new BookingResponse(
                    booking.getId(),
                    booking.getEventId(),
                    booking.getAttendeeId(),
                    booking.getTierName(),
                    booking.getBookingCode(),
                    booking.getBookingStatus(),
                    booking.getTicketsCount(),
                    booking.getAmount(),
                    booking.getCreatedAt(),
                    false,
                    "NOT_REQUIRED",
                    false,
                    BookingEventSummary.from(event)
            );
        }
    }

    public record TicketResponse(
            UUID ticket_id,
            int ticket_number,
            String ticket_code,
            UUID qr_nonce,
            boolean checked_in,
            Instant checked_in_at,
            UUID checked_in_by
    ) {
        public static TicketResponse from(Ticket ticket, int number) {
            String rawId = ticket.getId().toString().replace("-", "");
            String code = rawId.substring(Math.max(0, rawId.length() - 8)).toUpperCase();
            return new TicketResponse(
                    ticket.getId(),
                    number,
                    code,
                    ticket.getId(),
                    ticket.getCheckInStatus().name().equals("checked_in"),
                    ticket.getCheckedInAt(),
                    ticket.getCheckedInBy()
            );
        }
    }
}
