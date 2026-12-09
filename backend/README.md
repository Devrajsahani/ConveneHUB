# ConveneHub Backend (Java + Spring Boot + PostgreSQL)

REST API for ConveneHub's event management and ticketing platform, rebuilt with **Java 21**, **Spring Boot 3**, **Spring Security (JWT)**, **Spring Data JPA**, **Flyway**, and **PostgreSQL**.

## Tech Stack

- **Language:** Java 21
- **Framework:** Spring Boot 3.4 (Web, Data JPA, Security, Validation)
- **Database:** PostgreSQL + Flyway SQL migrations
- **Auth:** Stateless JWT (Access & Refresh tokens) + BCrypt password hashing + `@PreAuthorize` RBAC
- **QR Generation:** ZXing (`data:image/png;base64,...`)
- **API Docs:** OpenAPI 3 / Swagger UI (`/swagger-ui.html`)
- **Testing:** JUnit 5 + Spring Boot Test + MockMvc

## Architecture

```text
backend/
├── pom.xml
└── src/
    ├── main/
    │   ├── java/com/convenehub/api/
    │   │   ├── config/       # SecurityConfig (JWT filter, CORS), OpenApiConfig
    │   │   ├── controller/   # REST controllers under /api/v1
    │   │   ├── dto/          # Request/Response records with Bean Validation
    │   │   ├── entity/       # JPA entities mapped to PostgreSQL tables
    │   │   ├── exception/    # ApiException & @RestControllerAdvice handler
    │   │   ├── repository/   # Spring Data JPA repositories + pessimistic locking
    │   │   ├── security/     # JwtService & JwtAuthenticationFilter
    │   │   └── service/      # @Transactional business logic & ZXing QR service
    │   └── resources/
    │       ├── application.yml
    │       └── db/migration/V1__init_schema.sql
    └── test/
        └── java/com/convenehub/api/TicketingFlowIntegrationTest.java
```

## Setup (Arch Linux)

1. **Install JDK 21, Maven, and PostgreSQL:**
   ```bash
   sudo pacman -S jdk21-openjdk maven postgresql
   ```

2. **Initialize and start PostgreSQL:**
   ```bash
   sudo -u postgres initdb -D /var/lib/postgres/data
   sudo systemctl enable --now postgresql
   ```

3. **Create database and user:**
   ```bash
   sudo -u postgres psql -c "CREATE USER convenehub WITH PASSWORD 'convenehub';"
   sudo -u postgres psql -c "CREATE DATABASE convenehub OWNER convenehub;"
   ```

4. **Run tests:**
   ```bash
   cd backend
   mvn test
   ```

5. **Run the API server:**
   ```bash
   cd backend
   mvn spring-boot:run
   ```
   - API base: `http://localhost:3000/api/v1`
   - Swagger UI: `http://localhost:3000/swagger-ui.html`

## Core Endpoints

- **Health:** `GET /`, `GET /api/v1/health`
- **Auth:** `POST /api/v1/auth/register`, `POST /api/v1/auth/login`, `POST /api/v1/auth/refresh`, `GET /api/v1/auth/me`
- **Events:** `GET /api/v1/events`, `GET /api/v1/events/public`, `GET /api/v1/events/{id}`, `POST /api/v1/events`, `PATCH /api/v1/events/{id}`, `DELETE /api/v1/events/{id}`
- **Bookings:** `POST /api/v1/bookings`, `GET /api/v1/bookings`, `GET /api/v1/bookings/{id}`, `GET /api/v1/bookings/{id}/tickets`, `GET /api/v1/bookings/{id}/qr`, `POST /api/v1/bookings/{id}/cancel`
- **Tickets:** `GET /api/v1/tickets/{id}/qr`
- **Check-ins:** `POST /api/v1/checkins/qr`, `POST /api/v1/checkins/manual`, `GET /api/v1/checkins/event/{eventId}`
