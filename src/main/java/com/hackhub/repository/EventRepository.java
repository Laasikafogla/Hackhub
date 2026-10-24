package com.hackhub.repository;

import com.hackhub.model.entity.Event;
import com.hackhub.model.enums.EventStatus;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface EventRepository extends JpaRepository<Event, Long> {
    List<Event> findAllByOrderByCreatedAtDesc();
    List<Event> findByStatus(EventStatus status);
    List<Event> findByCreatedByIdOrderByCreatedAtDesc(Long userId);
}
