package com.convenehub.api.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

import java.util.UUID;

public final class CheckInDtos {

    private CheckInDtos() {}

    public record QrCheckInRequest(@NotBlank String qrPayload) {}

    public record ManualCheckInRequest(@NotNull UUID ticketId) {}
}
