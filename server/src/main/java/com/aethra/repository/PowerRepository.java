package com.aethra.repository;

import com.aethra.entity.Power;
import org.springframework.data.jpa.repository.JpaRepository;

/** Database access for powers. */
public interface PowerRepository extends JpaRepository<Power, Integer> {
}
