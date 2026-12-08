package com.aethra.repository;

import com.aethra.entity.HeroPower;
import com.aethra.entity.HeroPowerId;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

/** Database access for the 4 active power slots of a hero. */
public interface HeroPowerRepository extends JpaRepository<HeroPower, HeroPowerId> {
    List<HeroPower> findByIdHeroIdOrderByIdSlot(Long heroId);
}
