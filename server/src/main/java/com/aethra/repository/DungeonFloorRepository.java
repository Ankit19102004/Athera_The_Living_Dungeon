package com.aethra.repository;

import com.aethra.entity.DungeonFloor;
import org.springframework.data.jpa.repository.JpaRepository;

/** Database access for the 100 dungeon floors. */
public interface DungeonFloorRepository extends JpaRepository<DungeonFloor, Integer> {
}
