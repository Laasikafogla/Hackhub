package com.hackhub.repository;

import com.hackhub.model.entity.Round;
import com.hackhub.model.enums.RoundStatus;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface RoundRepository extends JpaRepository<Round, Long> {
    List<Round> findByEventIdOrderByNumberAsc(Long eventId);
    Optional<Round> findByEventIdAndNumber(Long eventId, int number);
    Optional<Round> findByEventIdAndStatus(Long eventId, RoundStatus status);
    int countByEventId(Long eventId);
}
