package com.aethra.repository;

import com.aethra.entity.HeroQuest;
import com.aethra.entity.HeroQuestId;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

/** Database access for the quests a hero has taken. */
public interface HeroQuestRepository extends JpaRepository<HeroQuest, HeroQuestId> {
    List<HeroQuest> findByIdHeroId(Long heroId);
    List<HeroQuest> findByIdHeroIdAndStatus(Long heroId, String status);
    Optional<HeroQuest> findByIdHeroIdAndIdQuestId(Long heroId, Integer questId);
    long countByIdHeroIdAndStatus(Long heroId, String status);
}
