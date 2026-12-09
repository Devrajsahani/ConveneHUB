package com.convenehub.api.repository;

import com.convenehub.api.entity.Event;
import com.convenehub.api.entity.EventStatus;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface EventRepository extends JpaRepository<Event, UUID> {

    @Query("""
            SELECT e FROM Event e
            WHERE (:status IS NULL OR e.status = :status)
              AND (:city IS NULL OR LOWER(e.city) = LOWER(:city))
            ORDER BY e.dateTime ASC
            """)
    List<Event> findFiltered(@Param("status") EventStatus status, @Param("city") String city);

    List<Event> findByOrganizerIdOrderByDateTimeDesc(UUID organizerId);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT e FROM Event e WHERE e.id = :id")
    Optional<Event> findByIdForUpdate(@Param("id") UUID id);
}
