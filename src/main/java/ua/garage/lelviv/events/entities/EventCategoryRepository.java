package ua.garage.lelviv.events.entities;

import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface EventCategoryRepository extends JpaRepository<EventCategory, Long> {

    boolean existsByNameIgnoreCase(String name);

    Optional<EventCategory> findByNameIgnoreCase(String name);

    List<EventCategory> findAllByOrderByNameAsc();
}
