package com.hackhub.repository;

import com.hackhub.model.entity.PanelJudge;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface PanelJudgeRepository extends JpaRepository<PanelJudge, Long> {
    List<PanelJudge> findByPanelId(Long panelId);
    List<PanelJudge> findByPanelRoundId(Long roundId);
    Optional<PanelJudge> findByPanelIdAndJudgeMemberId(Long panelId, Long judgeMemberId);
    List<PanelJudge> findByJudgeMemberId(Long judgeMemberId);
    Optional<PanelJudge> findByPanelRoundIdAndJudgeMemberId(Long roundId, Long judgeMemberId);
    boolean existsByPanelIdAndJudgeMemberId(Long panelId, Long judgeMemberId);
    void deleteByPanelRoundId(Long roundId);
}
