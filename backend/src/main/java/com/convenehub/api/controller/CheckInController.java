package com.convenehub.api.controller;

import com.convenehub.api.dto.CheckInDtos.ManualCheckInRequest;
import com.convenehub.api.dto.CheckInDtos.QrCheckInRequest;
import com.convenehub.api.entity.Ticket;
import com.convenehub.api.security.AuthenticatedUser;
import com.convenehub.api.service.CheckInService;
import jakarta.validation.Valid;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.Map;
import java.util.UUID;

@RestController
@RequestMapping("/api/v1/checkins")
@PreAuthorize("hasAnyRole('ORGANIZER', 'ADMIN')")
public class CheckInController {

    private final CheckInService checkInService;

    public CheckInController(CheckInService checkInService) {
        this.checkInService = checkInService;
    }

    @PostMapping("/qr")
    public Map<String, Object> checkInByQr(
            @Valid @RequestBody QrCheckInRequest request,
            @AuthenticationPrincipal AuthenticatedUser actor
    ) {
        Ticket ticket = checkInService.checkInByQr(request.qrPayload(), actor);
        return Map.of("success", true, "ticket", ticket);
    }

    @PostMapping("/manual")
    public Map<String, Object> checkInManual(
            @Valid @RequestBody ManualCheckInRequest request,
            @AuthenticationPrincipal AuthenticatedUser actor
    ) {
        Ticket ticket = checkInService.checkInManual(request.ticketId(), actor);
        return Map.of("success", true, "ticket", ticket);
    }

    @GetMapping("/event/{eventId}")
    public Map<String, Object> listEventCheckIns(
            @PathVariable UUID eventId,
            @AuthenticationPrincipal AuthenticatedUser actor
    ) {
        return Map.of("success", true, "checkins", checkInService.listEventCheckIns(eventId, actor));
    }
}
