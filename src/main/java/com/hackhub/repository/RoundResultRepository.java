package com.hackhub.repository;

import com.hackhub.model.entity.RoundResult;
import com.hackhub.model.enums.RoundResultStatus;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface RoundResultRepository extends JpaRepository<RoundResult, Long> {
    List<RoundResult> findByRoundIdOrderByRankInPanelAsc(Long roundId);
    List<RoundResult> findByRoundIdOrderByWeightedAvgDesc(Long roundId);
    List<RoundResult> findByRoundEventIdOrderByRoundNumberDesc(Long eventId);
    Optional<RoundResult> findByRoundIdAndTeamId(Long roundId, Long teamId);
    List<RoundResult> findByRoundIdAndStatus(Long roundId, RoundResultStatus status);
}
