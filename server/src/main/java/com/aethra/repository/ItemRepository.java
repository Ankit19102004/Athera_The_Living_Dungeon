package com.aethra.repository;

import com.aethra.entity.Item;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

/** Database access for items. */
public interface ItemRepository extends JpaRepository<Item, Integer> {
    List<Item> findAllByOrderByIdAsc();

    /** Items that can drop on `floor` (min_floor reached and a drop weight above 0), in id order. */
    @Query("select i from Item i where i.minFloor <= :floor and i.dropChance > 0 order by i.id")
    List<Item> findDroppable(@Param("floor") int floor);
}
