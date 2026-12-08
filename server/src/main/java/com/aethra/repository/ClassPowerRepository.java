package com.aethra.repository;

import com.aethra.entity.ClassPower;
import com.aethra.entity.ClassPowerId;
import com.aethra.entity.Power;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

/** Database access for class power pools. */
public interface ClassPowerRepository extends JpaRepository<ClassPower, ClassPowerId> {
    /** The 8 powers of a class, in seed order (the first 4 are a new hero's starting powers). */
    @Query("select cp.power from ClassPower cp where cp.id.classId = :classId order by cp.power.id")
    List<Power> findPoolByClassId(@Param("classId") Short classId);
}
