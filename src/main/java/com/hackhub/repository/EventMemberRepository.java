package com.hackhub.repository;

import com.hackhub.model.entity.EventMember;
import com.hackhub.model.enums.EventRole;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface EventMemberRepository extends JpaRepository<EventMember, Long> {
    Optional<EventMember> findByEventIdAndUserId(Long eventId, Long userId);
    Optional<EventMember> findByEventIdAndUserEmail(Long eventId, String email);
    List<EventMember> findByEventId(Long eventId);
    List<EventMember> findByEventIdAndRole(Long eventId, EventRole role);
    List<EventMember> findByUserId(Long userId);
    boolean existsByEventIdAndUserId(Long eventId, Long userId);
}
