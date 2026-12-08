package com.aethra.repository;

import com.aethra.entity.Quest;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

/** Database access for quest definitions. */
public interface QuestRepository extends JpaRepository<Quest, Integer> {
    List<Quest> findAllByOrderByIdAsc();
    List<Quest> findByQuestTypeOrderByIdAsc(String questType);
    Optional<Quest> findByTitle(String title);
}
