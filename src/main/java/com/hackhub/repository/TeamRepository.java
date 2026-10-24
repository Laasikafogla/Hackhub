package com.hackhub.repository;

import com.hackhub.model.entity.Team;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface TeamRepository extends JpaRepository<Team, Long> {
    List<Team> findByEventIdOrderByCreatedAtAsc(Long eventId);
    List<Team> findByEventIdAndDisqualifiedFalseOrderByCreatedAtAsc(Long eventId);
    Optional<Team> findByEventIdAndName(Long eventId, String name);
    boolean existsByEventIdAndName(Long eventId, String name);
    boolean existsByEventIdAndCreatedById(Long eventId, Long userId);
    Optional<Team> findByEventIdAndCreatedById(Long eventId, Long userId);
}
