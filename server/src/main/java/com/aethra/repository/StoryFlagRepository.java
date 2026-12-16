package com.aethra.repository;

import com.aethra.entity.StoryFlag;
import com.aethra.entity.StoryFlagId;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

/** Database access for the story flags of heroes. */
public interface StoryFlagRepository extends JpaRepository<StoryFlag, StoryFlagId> {
    @Query("select f.id.flagKey from StoryFlag f where f.id.heroId = :heroId and f.value = true")
    List<String> findFlagKeys(@Param("heroId") Long heroId);
}
