package com.aethra.repository;

import com.aethra.entity.ClassDef;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

/** Database access for the four hero classes. */
public interface ClassDefRepository extends JpaRepository<ClassDef, Short> {
    Optional<ClassDef> findByNameIgnoreCase(String name);
}
