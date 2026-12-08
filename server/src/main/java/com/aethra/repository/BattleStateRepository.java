package com.aethra.repository;

import com.aethra.entity.BattleState;
import org.springframework.data.jpa.repository.JpaRepository;

/** Database access for the fight in progress (key = hero id). */
public interface BattleStateRepository extends JpaRepository<BattleState, Long> {
}
