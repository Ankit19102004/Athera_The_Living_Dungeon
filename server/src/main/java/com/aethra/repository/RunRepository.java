package com.aethra.repository;

import com.aethra.entity.Run;
import java.util.List;
import java.util.Optional;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

/**
 * Database access for runs, including the leaderboard ranking query.
 * Rank order: win endings first, then the highest floor, then the shortest time, then the highest level.
 */
public interface RunRepository extends JpaRepository<Run, Long> {
    Optional<Run> findByHeroId(Long heroId);

    long countByFinishedAtIsNotNull();

    /** The best finished runs in rank order (ties keep a stable order by id). */
    @Query("""
            select r from Run r where r.finishedAt is not null
            order by case when r.won = true then 0 else 1 end,
                     r.floorReached desc, r.durationSeconds asc, r.level desc, r.id asc""")
    List<Run> findLeaderboard(Pageable page);

    /** How many finished runs are strictly better than the given values (rank = this + 1). */
    @Query("""
            select count(r) from Run r where r.finishedAt is not null and (
                (case when r.won = true then 0 else 1 end) < :winRank
             or ((case when r.won = true then 0 else 1 end) = :winRank and (
                    r.floorReached > :floor
                 or (r.floorReached = :floor and (
                        r.durationSeconds < :seconds
                     or (r.durationSeconds = :seconds and r.level > :level)))))
            )""")
    long countBetter(@Param("winRank") int winRank, @Param("floor") int floor,
                     @Param("seconds") long seconds, @Param("level") int level);
}
