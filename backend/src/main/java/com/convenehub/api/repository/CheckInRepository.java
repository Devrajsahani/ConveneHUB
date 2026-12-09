package com.convenehub.api.repository;

import com.convenehub.api.entity.CheckIn;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.UUID;

public interface CheckInRepository extends JpaRepository<CheckIn, UUID> {
    List<CheckIn> findByEventIdOrderByCreatedAtDesc(UUID eventId);
}
