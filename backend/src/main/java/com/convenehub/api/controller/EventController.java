package com.convenehub.api.controller;

import com.convenehub.api.dto.EventDtos.*;
import com.convenehub.api.entity.EventStatus;
import com.convenehub.api.security.AuthenticatedUser;
import com.convenehub.api.service.EventService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;
import java.util.UUID;

@RestController
@RequestMapping("/api/v1/events")
public class EventController {

    private final EventService eventService;

    public EventController(EventService eventService) {
        this.eventService = eventService;
    }

    @GetMapping
    public Map<String, Object> listEvents(
            @RequestParam(required = false) String city,
            @RequestParam(required = false) EventStatus status
    ) {
        List<EventResponse> events = eventService.listEvents(city, status);
        return Map.of("success", true, "events", events);
    }

    @GetMapping("/public")
    public Map<String, Object> listPublicEvents(@RequestParam(required = false) String city) {
        List<LegacyEventResponse> events = eventService.listPublicEvents(city);
        return Map.of("success", true, "events", events);
    }

    @GetMapping("/{id}")
    public Map<String, Object> getEvent(@PathVariable UUID id) {
        return Map.of("success", true, "event", eventService.getEvent(id));
    }

    @GetMapping("/organizer/{id}")
    @PreAuthorize("hasAnyRole('ORGANIZER', 'ADMIN')")
    public Map<String, Object> listByOrganizer(@PathVariable UUID id) {
        return Map.of("success", true, "events", eventService.listByOrganizer(id));
    }

    @PostMapping
    @PreAuthorize("hasAnyRole('ORGANIZER', 'ADMIN')")
    public ResponseEntity<Map<String, Object>> createEvent(
            @Valid @RequestBody CreateEventRequest request,
            @AuthenticationPrincipal AuthenticatedUser actor
    ) {
        EventResponse created = eventService.createEvent(request, actor);
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(Map.of("success", true, "event", created));
    }

    @RequestMapping(value = "/{id}", method = {RequestMethod.PATCH, RequestMethod.PUT})
    @PreAuthorize("hasAnyRole('ORGANIZER', 'ADMIN')")
    public Map<String, Object> updateEvent(
            @PathVariable UUID id,
            @Valid @RequestBody UpdateEventRequest request,
            @AuthenticationPrincipal AuthenticatedUser actor
    ) {
        EventResponse updated = eventService.updateEvent(id, request, actor);
        return Map.of("success", true, "event", updated);
    }

    @DeleteMapping("/{id}")
    @PreAuthorize("hasAnyRole('ORGANIZER', 'ADMIN')")
    public Map<String, Object> deleteEvent(
            @PathVariable UUID id,
            @AuthenticationPrincipal AuthenticatedUser actor
    ) {
        eventService.deleteEvent(id, actor);
        return Map.of("success", true, "message", "Event deleted");
    }
}
