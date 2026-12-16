package com.aethra.repository;

import com.aethra.entity.EnemyMove;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

/** Database access for enemy moves. */
public interface EnemyMoveRepository extends JpaRepository<EnemyMove, Integer> {
    /** All moves of an enemy type in a stable order (by id), so seeded rolls are repeatable. */
    List<EnemyMove> findByEnemyTypeOrderById(String enemyType);
}
