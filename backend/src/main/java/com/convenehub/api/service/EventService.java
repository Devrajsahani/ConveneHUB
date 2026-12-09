package com.convenehub.api.service;

import com.convenehub.api.dto.EventDtos.*;
import com.convenehub.api.entity.Event;
import com.convenehub.api.entity.EventStatus;
import com.convenehub.api.entity.TicketTier;
import com.convenehub.api.exception.ApiException;
import com.convenehub.api.repository.EventRepository;
import com.convenehub.api.security.AuthenticatedUser;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Service
public class EventService {

    private final EventRepository eventRepository;

    public EventService(EventRepository eventRepository) {
        this.eventRepository = eventRepository;
    }

    @Transactional(readOnly = true)
    public List<EventResponse> listEvents(String city, EventStatus status) {
        String normalizedCity = (city != null && !city.isBlank()) ? city.trim() : null;
        EventStatus effectiveStatus = status != null ? status : EventStatus.published;
        return eventRepository.findFiltered(effectiveStatus, normalizedCity)
                .stream()
                .map(EventResponse::from)
                .toList();
    }

    @Transactional(readOnly = true)
    public List<LegacyEventResponse> listPublicEvents(String city) {
        String normalizedCity = (city != null && !city.isBlank()) ? city.trim() : null;
        return eventRepository.findFiltered(EventStatus.published, normalizedCity)
                .stream()
                .map(LegacyEventResponse::from)
                .toList();
    }

    @Transactional(readOnly = true)
    public EventResponse getEvent(UUID eventId) {
        Event event = eventRepository.findById(eventId)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Event not found"));
        return EventResponse.from(event);
    }

    @Transactional(readOnly = true)
    public List<EventResponse> listByOrganizer(UUID organizerId) {
        return eventRepository.findByOrganizerIdOrderByDateTimeDesc(organizerId)
                .stream()
                .map(EventResponse::from)
                .toList();
    }

    @Transactional
    public EventResponse createEvent(CreateEventRequest req, AuthenticatedUser actor) {
        validateTierRules(req.ticketTiers());

        int totalTierQty = req.ticketTiers().stream().mapToInt(TicketTierRequest::quantity).sum();
        if (totalTierQty > req.capacity()) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "Total tier quantity cannot exceed event capacity");
        }

        Event event = new Event();
        event.setTenantId(actor.tenantId() != null ? actor.tenantId() : "default-tenant");
        event.setCampusId(req.campusId());
        event.setOrganizerId(actor.id());
        event.setTitle(req.title().trim());
        event.setDescription(req.description());
        event.setVenue(req.venue().trim());
        event.setCity(req.city());
        event.setDateTime(req.dateTime());
        event.setCapacity(req.capacity());
        event.setRemaining(req.capacity());
        event.setStatus(req.status() != null ? req.status() : EventStatus.draft);
        event.setEventImage(req.eventImage());
        event.setEntryInstructions(req.entryInstructions());
        event.setTerms(req.terms());

        for (TicketTierRequest tierReq : req.ticketTiers()) {
            TicketTier tier = new TicketTier();
            tier.setName(tierReq.name().trim());
            tier.setPrice(tierReq.price());
            tier.setQuantity(tierReq.quantity());
            tier.setSoldCount(0);
            event.addTier(tier);
        }

        Event saved = eventRepository.save(event);
        return EventResponse.from(saved);
    }

    @Transactional
    public EventResponse updateEvent(UUID eventId, UpdateEventRequest req, AuthenticatedUser actor) {
        Event event = eventRepository.findById(eventId)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Event not found"));

        enforceOrganizerOrAdmin(event, actor);

        if (req.title() != null) event.setTitle(req.title().trim());
        if (req.description() != null) event.setDescription(req.description());
        if (req.venue() != null) event.setVenue(req.venue().trim());
        if (req.city() != null) event.setCity(req.city());
        if (req.status() != null) event.setStatus(req.status());
        if (req.dateTime() != null) event.setDateTime(req.dateTime());
        if (req.eventImage() != null) event.setEventImage(req.eventImage());
        if (req.entryInstructions() != null) event.setEntryInstructions(req.entryInstructions());
        if (req.terms() != null) event.setTerms(req.terms());

        if (req.ticketTiers() != null && !req.ticketTiers().isEmpty()) {
            updateTiers(event, req.ticketTiers());
        }

        Event saved = eventRepository.save(event);
        return EventResponse.from(saved);
    }

    @Transactional
    public void deleteEvent(UUID eventId, AuthenticatedUser actor) {
        Event event = eventRepository.findById(eventId)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Event not found"));
        enforceOrganizerOrAdmin(event, actor);
        eventRepository.delete(event);
    }

    private void enforceOrganizerOrAdmin(Event event, AuthenticatedUser actor) {
        boolean isAdmin = "admin".equalsIgnoreCase(actor.role());
        if (!isAdmin && !event.getOrganizerId().equals(actor.id())) {
            throw new ApiException(HttpStatus.FORBIDDEN, "Forbidden");
        }
    }

    private void validateTierRules(List<TicketTierRequest> tiers) {
        Optional<TicketTierRequest> general = tiers.stream()
                .filter(t -> "general".equalsIgnoreCase(t.name().trim()))
                .findFirst();

        if (general.isEmpty()) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "Ticket tiers must include General");
        }

        Optional<TicketTierRequest> vip = tiers.stream()
                .filter(t -> "vip".equalsIgnoreCase(t.name().trim()))
                .findFirst();

        if (vip.isPresent() && general.get().price().compareTo(vip.get().price()) == 0) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "VIP and General prices must be different");
        }
    }

    private void updateTiers(Event event, List<TicketTierRequest> incoming) {
        TicketTierRequest nextGeneral = incoming.stream()
                .filter(t -> "general".equalsIgnoreCase(t.name().trim()))
                .findFirst()
                .orElseThrow(() -> new ApiException(HttpStatus.BAD_REQUEST, "Ticket tiers must include General"));

        Optional<TicketTierRequest> nextVip = incoming.stream()
                .filter(t -> "vip".equalsIgnoreCase(t.name().trim()))
                .findFirst();

        if (nextVip.isPresent() && nextGeneral.price().compareTo(nextVip.get().price()) == 0) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "VIP and General prices must be different");
        }

        for (TicketTier existing : event.getTicketTiers()) {
            if ("general".equalsIgnoreCase(existing.getName())) {
                existing.setPrice(nextGeneral.price());
            } else if ("vip".equalsIgnoreCase(existing.getName()) && nextVip.isPresent()) {
                existing.setPrice(nextVip.get().price());
            }
        }

        if (nextVip.isEmpty()) {
            TicketTier vipTier = event.getTicketTiers().stream()
                    .filter(t -> "vip".equalsIgnoreCase(t.getName()))
                    .findFirst()
                    .orElse(null);

            if (vipTier != null) {
                if (vipTier.getSoldCount() > 0) {
                    throw new ApiException(HttpStatus.BAD_REQUEST, "Cannot remove VIP tier after VIP tickets are sold");
                }
                event.getTicketTiers().remove(vipTier);
            }
        }
    }
}
