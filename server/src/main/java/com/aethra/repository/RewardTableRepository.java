package com.aethra.repository;

import com.aethra.entity.RewardTableEntry;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

/** Database access for the random-reward table. */
public interface RewardTableRepository extends JpaRepository<RewardTableEntry, Integer> {
    List<RewardTableEntry> findAllByOrderByIdAsc();
}
