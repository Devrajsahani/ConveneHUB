package com.convenehub.api.controller;

import com.convenehub.api.dto.BookingDtos.CreateBookingRequest;
import com.convenehub.api.security.AuthenticatedUser;
import com.convenehub.api.service.BookingService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.Map;
import java.util.UUID;

@RestController
@RequestMapping("/api/v1/bookings")
@PreAuthorize("hasAnyRole('ATTENDEE', 'ADMIN', 'ORGANIZER', 'PROMOTER')")
public class BookingController {

    private final BookingService bookingService;

    public BookingController(BookingService bookingService) {
        this.bookingService = bookingService;
    }

    @PostMapping
    public ResponseEntity<Map<String, Object>> createBooking(
            @Valid @RequestBody CreateBookingRequest request,
            @AuthenticationPrincipal AuthenticatedUser actor
    ) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(bookingService.createBooking(request, actor));
    }

    @GetMapping
    public Map<String, Object> listMyBookings(@AuthenticationPrincipal AuthenticatedUser actor) {
        return Map.of("success", true, "bookings", bookingService.listMyBookings(actor.id()));
    }

    @GetMapping("/me")
    public Map<String, Object> listMyRawBookings(@AuthenticationPrincipal AuthenticatedUser actor) {
        return Map.of("success", true, "bookings", bookingService.listMyRawBookings(actor.id()));
    }

    @GetMapping("/{id}")
    public Map<String, Object> getBooking(
            @PathVariable UUID id,
            @AuthenticationPrincipal AuthenticatedUser actor
    ) {
        return bookingService.getBookingDetails(id, actor);
    }

    @GetMapping("/{id}/tickets")
    public Map<String, Object> getBookingTickets(
            @PathVariable UUID id,
            @AuthenticationPrincipal AuthenticatedUser actor
    ) {
        return bookingService.getBookingTickets(id, actor);
    }

    @GetMapping("/{id}/qr")
    public Map<String, Object> getBookingQr(
            @PathVariable UUID id,
            @AuthenticationPrincipal AuthenticatedUser actor
    ) {
        return Map.of("success", true, "qr_code", bookingService.getBookingQrCode(id, actor));
    }

    @PostMapping("/{id}/cancel")
    public Map<String, Object> cancelBooking(
            @PathVariable UUID id,
            @AuthenticationPrincipal AuthenticatedUser actor
    ) {
        bookingService.cancelBooking(id, actor);
        return Map.of("success", true, "message", "Booking cancelled");
    }

    @PostMapping("/{id}/create-missing-tickets")
    public Map<String, Object> createMissingTickets(
            @PathVariable UUID id,
            @AuthenticationPrincipal AuthenticatedUser actor
    ) {
        int created = bookingService.createMissingTickets(id, actor);
        String msg = created == 0
                ? "No missing tickets found"
                : "Created " + created + " missing tickets";
        return Map.of("success", true, "created", created, "message", msg);
    }
}
