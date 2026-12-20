package ua.garage.lelviv.events.entities;

import java.time.LocalDateTime;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface EventRepository extends JpaRepository<Event, Long>, JpaSpecificationExecutor<Event> {

    @Modifying
    @Query(value = "SET LOCAL hnsw.iterative_scan = 'relaxed_order'", nativeQuery = true)
    void enableHnswIterativeScan();

    @Query(
            value = "SELECT * FROM events WHERE embedding IS NOT NULL "
                    + "AND (CAST(:from AS timestamp) IS NULL OR event_start >= CAST(:from AS timestamp)) "
                    + "AND (CAST(:to AS timestamp) IS NULL OR event_start <= CAST(:to AS timestamp)) "
                    + "AND (:freeOnly = false OR price = 0) "
                    + "AND (:upcomingOnly = false OR event_start >= CAST(:now AS timestamp)) "
                    + "ORDER BY embedding <=> CAST(:targetVector AS vector) LIMIT :limit",
            nativeQuery = true)
    List<Event> findSimilarEvents(
            @Param("targetVector") String targetVector,
            @Param("from") LocalDateTime from,
            @Param("to") LocalDateTime to,
            @Param("freeOnly") boolean freeOnly,
            @Param("upcomingOnly") boolean upcomingOnly,
            @Param("now") LocalDateTime now,
            @Param("limit") int limit);

    @Modifying
    @Query(value = "UPDATE events SET embedding = CAST(:embedding AS vector) WHERE id = :id", nativeQuery = true)
    void updateEmbedding(@Param("id") Long id, @Param("embedding") String embedding);

    @Modifying
    @Query(value = "UPDATE events SET embedding = NULL WHERE id = :id", nativeQuery = true)
    void clearEmbedding(@Param("id") Long id);

    @Query(value = "SELECT COUNT(*) FROM events WHERE embedding IS NOT NULL", nativeQuery = true)
    long countEventsWithEmbedding();
}
