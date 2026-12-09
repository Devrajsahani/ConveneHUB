package com.convenehub.api.dto;

import com.convenehub.api.entity.Event;
import com.convenehub.api.entity.EventStatus;
import com.convenehub.api.entity.TicketTier;
import jakarta.validation.Valid;
import jakarta.validation.constraints.*;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.Comparator;
import java.util.List;
import java.util.UUID;

public final class EventDtos {

    private EventDtos() {}

    public record TicketTierRequest(
            @NotBlank String name,
            @NotNull @DecimalMin("0.0") BigDecimal price,
            @NotNull @Min(1) Integer quantity
    ) {}

    public record CreateEventRequest(
            @NotBlank @Size(min = 2) String title,
            String description,
            @NotBlank @Size(min = 2) String venue,
            String city,
            @NotNull Instant dateTime,
            @NotNull @Min(1) Integer capacity,
            EventStatus status,
            String eventImage,
            String entryInstructions,
            String terms,
            String campusId,
            @NotEmpty @Valid List<TicketTierRequest> ticketTiers
    ) {}

    public record UpdateEventRequest(
            @Size(min = 2) String title,
            String description,
            @Size(min = 2) String venue,
            String city,
            Instant dateTime,
            EventStatus status,
            String eventImage,
            String entryInstructions,
            String terms,
            List<TicketTierRequest> ticketTiers
    ) {}

    public record TicketTierResponse(
            UUID id,
            String name,
            BigDecimal price,
            int quantity,
            int soldCount,
            int remaining
    ) {
        public static TicketTierResponse from(TicketTier tier) {
            return new TicketTierResponse(
                    tier.getId(),
                    tier.getName(),
                    tier.getPrice(),
                    tier.getQuantity(),
                    tier.getSoldCount(),
                    tier.getRemaining()
            );
        }
    }

    public record EventResponse(
            UUID id,
            String tenantId,
            String campusId,
            UUID organizerId,
            String title,
            String description,
            String venue,
            String city,
            Instant dateTime,
            int capacity,
            int remaining,
            EventStatus status,
            String eventImage,
            String entryInstructions,
            String terms,
            List<TicketTierResponse> ticketTiers,
            Instant createdAt,
            Instant updatedAt
    ) {
        public static EventResponse from(Event event) {
            return new EventResponse(
                    event.getId(),
                    event.getTenantId(),
                    event.getCampusId(),
                    event.getOrganizerId(),
                    event.getTitle(),
                    event.getDescription(),
                    event.getVenue(),
                    event.getCity(),
                    event.getDateTime(),
                    event.getCapacity(),
                    event.getRemaining(),
                    event.getStatus(),
                    event.getEventImage(),
                    event.getEntryInstructions(),
                    event.getTerms(),
                    event.getTicketTiers().stream().map(TicketTierResponse::from).toList(),
                    event.getCreatedAt(),
                    event.getUpdatedAt()
            );
        }
    }

    public record LegacyTicketTierResponse(
            String name,
            BigDecimal price,
            int quantity,
            int sold_count,
            int remaining
    ) {}

    public record LegacyEventResponse(
            UUID event_id,
            String title,
            String description,
            String venue_name,
            String venue_address,
            String city,
            Instant date_time,
            int capacity,
            int remaining,
            EventStatus status,
            BigDecimal ticket_price,
            List<LegacyTicketTierResponse> ticket_tiers,
            String event_image,
            String entry_instructions,
            String terms,
            Instant created_at
    ) {
        public static LegacyEventResponse from(Event event) {
            BigDecimal minPrice = event.getTicketTiers().stream()
                    .map(TicketTier::getPrice)
                    .min(Comparator.naturalOrder())
                    .orElse(BigDecimal.ZERO);

            List<LegacyTicketTierResponse> tiers = event.getTicketTiers().stream()
                    .map(t -> new LegacyTicketTierResponse(
                            t.getName(),
                            t.getPrice(),
                            t.getQuantity(),
                            t.getSoldCount(),
                            t.getRemaining()
                    ))
                    .toList();

            return new LegacyEventResponse(
                    event.getId(),
                    event.getTitle(),
                    event.getDescription() != null ? event.getDescription() : "",
                    event.getVenue(),
                    event.getVenue(),
                    event.getCity() != null ? event.getCity() : "",
                    event.getDateTime(),
                    event.getCapacity(),
                    event.getRemaining(),
                    event.getStatus(),
                    minPrice,
                    tiers,
                    event.getEventImage() != null ? event.getEventImage() : "",
                    event.getEntryInstructions() != null ? event.getEntryInstructions() : "",
                    event.getTerms() != null ? event.getTerms() : "",
                    event.getCreatedAt()
            );
        }
    }
}
