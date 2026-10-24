package com.hackhub.repository;

import com.hackhub.model.entity.PanelTeam;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface PanelTeamRepository extends JpaRepository<PanelTeam, Long> {
    List<PanelTeam> findByPanelId(Long panelId);
    List<PanelTeam> findByPanelRoundId(Long roundId);
    Optional<PanelTeam> findByPanelRoundIdAndTeamId(Long roundId, Long teamId);
    Optional<PanelTeam> findByPanelIdAndTeamId(Long panelId, Long teamId);
    boolean existsByPanelRoundIdAndTeamId(Long roundId, Long teamId);
    void deleteByPanelRoundId(Long roundId);
    void deleteByPanelRoundIdAndTeamId(Long roundId, Long teamId);
}
