package com.convenehub.api.service;

import com.convenehub.api.dto.BookingDtos.*;
import com.convenehub.api.entity.*;
import com.convenehub.api.exception.ApiException;
import com.convenehub.api.repository.BookingRepository;
import com.convenehub.api.repository.EventRepository;
import com.convenehub.api.repository.TicketRepository;
import com.convenehub.api.security.AuthenticatedUser;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.security.SecureRandom;
import java.util.*;
import java.util.function.Function;
import java.util.stream.Collectors;

@Service
public class BookingService {

    private static final String CODE_CHARS = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789";
    private static final SecureRandom RANDOM = new SecureRandom();

    private final BookingRepository bookingRepository;
    private final EventRepository eventRepository;
    private final TicketRepository ticketRepository;
    private final QrCodeService qrCodeService;
    private final ObjectMapper objectMapper;

    public BookingService(
            BookingRepository bookingRepository,
            EventRepository eventRepository,
            TicketRepository ticketRepository,
            QrCodeService qrCodeService,
            ObjectMapper objectMapper
    ) {
        this.bookingRepository = bookingRepository;
        this.eventRepository = eventRepository;
        this.ticketRepository = ticketRepository;
        this.qrCodeService = qrCodeService;
        this.objectMapper = objectMapper;
    }

    @Transactional
    public Map<String, Object> createBooking(CreateBookingRequest req, AuthenticatedUser actor) {
        Event event = eventRepository.findByIdForUpdate(req.eventId())
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Event not found"));

        if (event.getStatus() != EventStatus.published) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "Event is not open for booking");
        }

        TicketTier tier = resolveTier(event, req.tierName());
        int count = req.ticketsCount();

        if (tier.getRemaining() < count || event.getRemaining() < count) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "Not enough tickets available");
        }

        String bookingCode = generateUniqueBookingCode();
        BigDecimal totalAmount = tier.getPrice().multiply(BigDecimal.valueOf(count));

        Booking booking = new Booking();
        booking.setEventId(event.getId());
        booking.setAttendeeId(actor.id());
        booking.setTierName(tier.getName());
        booking.setTicketPrice(tier.getPrice());
        booking.setTicketsCount(count);
        booking.setAmount(totalAmount);
        booking.setBookingCode(bookingCode);
        booking.setBookingStatus(BookingStatus.confirmed);
        booking.setPaymentStatus(PaymentStatus.paid);

        Booking savedBooking = bookingRepository.save(booking);

        event.setRemaining(event.getRemaining() - count);
        tier.setSoldCount(tier.getSoldCount() + count);
        eventRepository.save(event);

        List<UUID> ticketIds = createTicketsForBooking(savedBooking, count);

        return Map.of(
                "success", true,
                "booking", BookingResponse.from(savedBooking, event),
                "ticketIds", ticketIds
        );
    }

    @Transactional(readOnly = true)
    public List<BookingResponse> listMyBookings(UUID attendeeId) {
        List<Booking> bookings = bookingRepository.findByAttendeeIdOrderByCreatedAtDesc(attendeeId);
        if (bookings.isEmpty()) {
            return List.of();
        }

        Set<UUID> eventIds = bookings.stream().map(Booking::getEventId).collect(Collectors.toSet());
        Map<UUID, Event> eventMap = eventRepository.findAllById(eventIds).stream()
                .collect(Collectors.toMap(Event::getId, Function.identity()));

        return bookings.stream()
                .map(b -> BookingResponse.from(b, eventMap.get(b.getEventId())))
                .toList();
    }

    @Transactional(readOnly = true)
    public List<Booking> listMyRawBookings(UUID attendeeId) {
        return bookingRepository.findByAttendeeIdOrderByCreatedAtDesc(attendeeId);
    }

    @Transactional(readOnly = true)
    public Map<String, Object> getBookingDetails(UUID bookingId, AuthenticatedUser actor) {
        Booking booking = findOwnedOrAdmin(bookingId, actor);
        List<Ticket> tickets = ticketRepository.findByBookingIdOrderByCreatedAtAsc(booking.getId());
        return Map.of("success", true, "booking", booking, "tickets", tickets);
    }

    @Transactional(readOnly = true)
    public Map<String, Object> getBookingTickets(UUID bookingId, AuthenticatedUser actor) {
        Booking booking = findOwnedOrAdmin(bookingId, actor);
        List<Ticket> tickets = ticketRepository.findByBookingIdOrderByCreatedAtAsc(booking.getId());

        List<TicketResponse> mapped = new ArrayList<>(tickets.size());
        for (int i = 0; i < tickets.size(); i++) {
            mapped.add(TicketResponse.from(tickets.get(i), i + 1));
        }

        return Map.of(
                "success", true,
                "tickets", mapped,
                "booking", BookingResponse.from(booking, null)
        );
    }

    @Transactional(readOnly = true)
    public String getBookingQrCode(UUID bookingId, AuthenticatedUser actor) {
        Booking booking = findOwnedOrAdmin(bookingId, actor);
        Ticket firstTicket = ticketRepository.findFirstByBookingIdOrderByCreatedAtAsc(booking.getId())
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "No tickets found for booking"));
        return qrCodeService.toDataUrl(firstTicket.getQrPayload());
    }

    @Transactional(readOnly = true)
    public Map<String, Object> getTicketQrCode(UUID ticketId, AuthenticatedUser actor) {
        Ticket ticket = ticketRepository.findById(ticketId)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Ticket not found"));
        findOwnedOrAdmin(ticket.getBookingId(), actor);

        String qrDataUrl = qrCodeService.toDataUrl(ticket.getQrPayload());
        return Map.of(
                "success", true,
                "ticketId", ticket.getId().toString(),
                "qrCode", qrDataUrl,
                "qr_code", qrDataUrl
        );
    }

    @Transactional
    public void cancelBooking(UUID bookingId, AuthenticatedUser actor) {
        Booking booking = findOwnedOrAdmin(bookingId, actor);
        if (booking.getBookingStatus() == BookingStatus.cancelled) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "Booking already cancelled");
        }

        booking.setBookingStatus(BookingStatus.cancelled);
        bookingRepository.save(booking);

        eventRepository.findByIdForUpdate(booking.getEventId()).ifPresent(event -> {
            event.setRemaining(event.getRemaining() + booking.getTicketsCount());
            event.getTicketTiers().stream()
                    .filter(t -> t.getName().equalsIgnoreCase(booking.getTierName()))
                    .findFirst()
                    .ifPresent(t -> t.setSoldCount(Math.max(0, t.getSoldCount() - booking.getTicketsCount())));
            eventRepository.save(event);
        });

        ticketRepository.deleteByBookingId(booking.getId());
    }

    @Transactional
    public int createMissingTickets(UUID bookingId, AuthenticatedUser actor) {
        Booking booking = findOwnedOrAdmin(bookingId, actor);
        int existing = ticketRepository.findByBookingIdOrderByCreatedAtAsc(booking.getId()).size();
        int missing = Math.max(0, booking.getTicketsCount() - existing);
        if (missing == 0) {
            return 0;
        }
        createTicketsForBooking(booking, missing);
        return missing;
    }

    private Booking findOwnedOrAdmin(UUID bookingId, AuthenticatedUser actor) {
        Booking booking = bookingRepository.findById(bookingId)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Booking not found"));
        boolean isAdmin = "admin".equalsIgnoreCase(actor.role());
        if (!isAdmin && !booking.getAttendeeId().equals(actor.id())) {
            throw new ApiException(HttpStatus.FORBIDDEN, "Forbidden");
        }
        return booking;
    }

    private TicketTier resolveTier(Event event, String tierName) {
        if (event.getTicketTiers().isEmpty()) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "Invalid ticket tier");
        }
        if (tierName == null || tierName.isBlank()) {
            return event.getTicketTiers().get(0);
        }
        return event.getTicketTiers().stream()
                .filter(t -> t.getName().equalsIgnoreCase(tierName.trim()))
                .findFirst()
                .orElseThrow(() -> new ApiException(HttpStatus.BAD_REQUEST, "Invalid ticket tier"));
    }

    private List<UUID> createTicketsForBooking(Booking booking, int count) {
        List<UUID> ticketIds = new ArrayList<>(count);
        for (int i = 0; i < count; i++) {
            Ticket ticket = new Ticket();
            ticket.setBookingId(booking.getId());
            ticket.setEventId(booking.getEventId());
            ticket.setAttendeeId(booking.getAttendeeId());
            ticket.setTierName(booking.getTierName());
            ticket.setPrice(booking.getTicketPrice());
            ticket.setQrPayload("pending");
            ticket.setCheckInStatus(CheckInStatus.pending);
            Ticket saved = ticketRepository.save(ticket);

            saved.setQrPayload(serializeQrPayload(saved));
            ticketRepository.save(saved);
            ticketIds.add(saved.getId());
        }
        return ticketIds;
    }

    private String serializeQrPayload(Ticket ticket) {
        Map<String, String> payload = new LinkedHashMap<>();
        payload.put("ticketId", ticket.getId().toString());
        payload.put("eventId", ticket.getEventId().toString());
        payload.put("bookingId", ticket.getBookingId().toString());
        payload.put("attendeeId", ticket.getAttendeeId().toString());
        try {
            return objectMapper.writeValueAsString(payload);
        } catch (JsonProcessingException ex) {
            throw new ApiException(HttpStatus.INTERNAL_SERVER_ERROR, "Failed to encode QR payload");
        }
    }

    private String generateUniqueBookingCode() {
        for (int attempt = 0; attempt < 5; attempt++) {
            StringBuilder sb = new StringBuilder("CVH-");
            for (int i = 0; i < 8; i++) {
                sb.append(CODE_CHARS.charAt(RANDOM.nextInt(CODE_CHARS.length())));
            }
            String code = sb.toString();
            if (!bookingRepository.existsByBookingCode(code)) {
                return code;
            }
        }
        throw new ApiException(HttpStatus.INTERNAL_SERVER_ERROR, "Failed to generate booking code");
    }
}
