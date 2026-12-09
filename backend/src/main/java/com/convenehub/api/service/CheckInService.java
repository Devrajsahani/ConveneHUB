package com.convenehub.api.service;

import com.convenehub.api.entity.*;
import com.convenehub.api.exception.ApiException;
import com.convenehub.api.repository.CheckInRepository;
import com.convenehub.api.repository.EventRepository;
import com.convenehub.api.repository.TicketRepository;
import com.convenehub.api.security.AuthenticatedUser;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

@Service
public class CheckInService {

    private final TicketRepository ticketRepository;
    private final CheckInRepository checkInRepository;
    private final EventRepository eventRepository;
    private final ObjectMapper objectMapper;

    public CheckInService(
            TicketRepository ticketRepository,
            CheckInRepository checkInRepository,
            EventRepository eventRepository,
            ObjectMapper objectMapper
    ) {
        this.ticketRepository = ticketRepository;
        this.checkInRepository = checkInRepository;
        this.eventRepository = eventRepository;
        this.objectMapper = objectMapper;
    }

    @Transactional
    public Ticket checkInByQr(String qrPayload, AuthenticatedUser actor) {
        UUID ticketId = extractTicketIdFromQr(qrPayload);
        return processCheckIn(ticketId, actor, CheckInMethod.qr);
    }

    @Transactional
    public Ticket checkInManual(UUID ticketId, AuthenticatedUser actor) {
        return processCheckIn(ticketId, actor, CheckInMethod.manual);
    }

    @Transactional(readOnly = true)
    public List<CheckIn> listEventCheckIns(UUID eventId, AuthenticatedUser actor) {
        ensureCanManageEvent(actor, eventId);
        return checkInRepository.findByEventIdOrderByCreatedAtDesc(eventId);
    }

    private Ticket processCheckIn(UUID ticketId, AuthenticatedUser actor, CheckInMethod method) {
        Ticket ticket = ticketRepository.findById(ticketId)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Ticket not found"));

        ensureCanManageEvent(actor, ticket.getEventId());

        if (ticket.getCheckInStatus() == CheckInStatus.checked_in) {
            throw new ApiException(HttpStatus.CONFLICT, "Ticket already checked in");
        }

        ticket.setCheckInStatus(CheckInStatus.checked_in);
        ticket.setCheckedInAt(Instant.now());
        ticket.setCheckedInBy(actor.id());
        Ticket savedTicket = ticketRepository.save(ticket);

        CheckIn checkIn = new CheckIn();
        checkIn.setTicketId(savedTicket.getId());
        checkIn.setEventId(savedTicket.getEventId());
        checkIn.setBookingId(savedTicket.getBookingId());
        checkIn.setAttendeeId(savedTicket.getAttendeeId());
        checkIn.setScannedBy(actor.id());
        checkIn.setMethod(method);
        checkInRepository.save(checkIn);

        return savedTicket;
    }

    private void ensureCanManageEvent(AuthenticatedUser actor, UUID eventId) {
        if ("admin".equalsIgnoreCase(actor.role())) {
            return;
        }
        Event event = eventRepository.findById(eventId)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Event not found"));
        if (!event.getOrganizerId().equals(actor.id())) {
            throw new ApiException(HttpStatus.FORBIDDEN, "Forbidden");
        }
    }

    private UUID extractTicketIdFromQr(String qrPayload) {
        JsonNode node;
        try {
            node = objectMapper.readTree(qrPayload);
        } catch (JsonProcessingException ex) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "QR payload is not valid JSON");
        }

        JsonNode ticketIdNode = node.get("ticketId");
        if (ticketIdNode == null || ticketIdNode.asText().isBlank()) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "QR payload missing ticketId");
        }

        try {
            return UUID.fromString(ticketIdNode.asText().trim());
        } catch (IllegalArgumentException ex) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "Invalid ticketId in QR payload");
        }
    }
}
