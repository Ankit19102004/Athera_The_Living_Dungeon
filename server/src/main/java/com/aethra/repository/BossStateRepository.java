package com.aethra.repository;

import com.aethra.entity.BossState;
import org.springframework.data.jpa.repository.JpaRepository;

/** Database access for the boss fight of a hero (key = hero id). */
public interface BossStateRepository extends JpaRepository<BossState, Long> {
}
