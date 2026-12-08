package com.aethra.repository;

import com.aethra.entity.Hero;
import jakarta.persistence.LockModeType;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

/** Database access for heroes. */
public interface HeroRepository extends JpaRepository<Hero, Long> {
    /**
     * Loads the hero with SELECT ... FOR UPDATE, so a second request for the same hero waits
     * until the first transaction ends. Must be called inside a transaction.
     */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select h from Hero h where h.id = :id")
    Optional<Hero> findByIdForUpdate(@Param("id") Long id);
}
