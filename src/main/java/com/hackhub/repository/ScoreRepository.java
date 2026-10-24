package com.hackhub.repository;

import com.hackhub.model.entity.Score;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface ScoreRepository extends JpaRepository<Score, Long> {
    List<Score> findByRoundId(Long roundId);
    List<Score> findByPanelId(Long panelId);
    List<Score> findByTeamId(Long teamId);
    List<Score> findByRoundIdAndTeamId(Long roundId, Long teamId);
    List<Score> findByRoundIdAndJudgeMemberId(Long roundId, Long judgeMemberId);
    Optional<Score> findByJudgeMemberIdAndTeamIdAndCriterionId(Long judgeMemberId, Long teamId, Long criterionId);
    boolean existsByRoundId(Long roundId);
    boolean existsByCriterionId(Long criterionId);
}
