package com.aethra.repository;

import com.aethra.entity.StoryFlagDef;
import org.springframework.data.jpa.repository.JpaRepository;

/** Database access for the story flag definitions (key = flag name). */
public interface StoryFlagDefRepository extends JpaRepository<StoryFlagDef, String> {
}
