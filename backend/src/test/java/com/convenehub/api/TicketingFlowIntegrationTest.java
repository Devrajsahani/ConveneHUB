package com.convenehub.api;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

import static org.hamcrest.Matchers.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class TicketingFlowIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Test
    void fullTicketingLifecycleWorksEndToEnd() throws Exception {
        // 1. Health check
        mockMvc.perform(get("/api/v1/health"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.status").value("ok"));

        // 2. Register Organizer and Attendee
        String organizerToken = registerAndGetToken("Priya Organizer", "organizer@convenehub.test", "organizer");
        String attendeeToken = registerAndGetToken("Devraj Attendee", "attendee@convenehub.test", "attendee");

        // 3. Attendee cannot create an event (RBAC 403)
        String eventPayload = """
                {
                  "title": "Spring Boot Summit",
                  "description": "Hands-on Java and PostgreSQL workshop",
                  "venue": "Main Auditorium",
                  "city": "Bengaluru",
                  "dateTime": "2027-02-15T10:00:00Z",
                  "capacity": 100,
                  "status": "published",
                  "ticketTiers": [
                    { "name": "General", "price": 499.00, "quantity": 80 },
                    { "name": "VIP", "price": 1499.00, "quantity": 20 }
                  ]
                }
                """;

        mockMvc.perform(post("/api/v1/events")
                        .header("Authorization", "Bearer " + attendeeToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(eventPayload))
                .andExpect(status().isForbidden());

        // 4. Organizer creates published event
        MvcResult eventResult = mockMvc.perform(post("/api/v1/events")
                        .header("Authorization", "Bearer " + organizerToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(eventPayload))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.event.remaining").value(100))
                .andReturn();

        JsonNode eventJson = objectMapper.readTree(eventResult.getResponse().getContentAsString());
        String eventId = eventJson.get("event").get("id").asText();

        // 5. Public listing returns the published event
        mockMvc.perform(get("/api/v1/events/public").param("city", "Bengaluru"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.events", hasSize(1)))
                .andExpect(jsonPath("$.events[0].title").value("Spring Boot Summit"));

        // 6. Attendee books 2 General tickets
        String bookingPayload = """
                {
                  "eventId": "%s",
                  "tierName": "General",
                  "ticketsCount": 2
                }
                """.formatted(eventId);

        MvcResult bookingResult = mockMvc.perform(post("/api/v1/bookings")
                        .header("Authorization", "Bearer " + attendeeToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(bookingPayload))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.booking.tickets_count").value(2))
                .andExpect(jsonPath("$.ticketIds", hasSize(2)))
                .andReturn();

        JsonNode bookingJson = objectMapper.readTree(bookingResult.getResponse().getContentAsString());
        String bookingId = bookingJson.get("booking").get("booking_id").asText();
        String firstTicketId = bookingJson.get("ticketIds").get(0).asText();

        // Capacity decreased to 98
        mockMvc.perform(get("/api/v1/events/{id}", eventId))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.event.remaining").value(98));

        // 7. Attendee fetches QR code for ticket
        mockMvc.perform(get("/api/v1/tickets/{id}/qr", firstTicketId)
                        .header("Authorization", "Bearer " + attendeeToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.qrCode", startsWith("data:image/png;base64,")));

        // 8. Organizer checks in ticket (succeeds), duplicate check-in returns 409 Conflict
        String manualCheckIn = """
                { "ticketId": "%s" }
                """.formatted(firstTicketId);

        mockMvc.perform(post("/api/v1/checkins/manual")
                        .header("Authorization", "Bearer " + organizerToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(manualCheckIn))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.ticket.checkInStatus").value("checked_in"));

        mockMvc.perform(post("/api/v1/checkins/manual")
                        .header("Authorization", "Bearer " + organizerToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(manualCheckIn))
                .andExpect(status().isConflict());

        // 9. Attendee cancels booking -> capacity restored to 100
        mockMvc.perform(post("/api/v1/bookings/{id}/cancel", bookingId)
                        .header("Authorization", "Bearer " + attendeeToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true));

        mockMvc.perform(get("/api/v1/events/{id}", eventId))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.event.remaining").value(100));
    }

    private String registerAndGetToken(String fullName, String email, String role) throws Exception {
        String body = """
                {
                  "fullName": "%s",
                  "email": "%s",
                  "password": "password123",
                  "role": "%s"
                }
                """.formatted(fullName, email, role);

        MvcResult result = mockMvc.perform(post("/api/v1/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isCreated())
                .andReturn();

        JsonNode json = objectMapper.readTree(result.getResponse().getContentAsString());
        return json.get("accessToken").asText();
    }
}
