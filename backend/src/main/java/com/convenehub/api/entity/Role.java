package com.convenehub.api.entity;

public enum Role {
    admin,
    organizer,
    promoter,
    attendee;

    public static Role fromInput(String raw) {
        if (raw == null || raw.isBlank()) {
            return attendee;
        }
        return switch (raw.trim().toLowerCase()) {
            case "admin", "admin_team" -> admin;
            case "organizer", "movie_team" -> organizer;
            case "promoter" -> promoter;
            default -> attendee;
        };
    }
}
