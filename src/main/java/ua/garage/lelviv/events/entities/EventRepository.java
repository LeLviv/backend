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
    @Query(
            value = "UPDATE events SET embedding = CAST(:embedding AS vector), embedding_model = :model WHERE id = :id",
            nativeQuery = true)
    void updateEmbedding(@Param("id") Long id, @Param("embedding") String embedding, @Param("model") String model);

    @Modifying
    @Query(value = "UPDATE events SET embedding = NULL, embedding_model = NULL WHERE id = :id", nativeQuery = true)
    void clearEmbedding(@Param("id") Long id);

    @Query(value = "SELECT COUNT(*) FROM events WHERE embedding IS NOT NULL", nativeQuery = true)
    long countEventsWithEmbedding();

    @Query(
            value = "SELECT COALESCE(embedding_model, 'unknown') AS model, COUNT(*) AS cnt "
                    + "FROM events WHERE embedding IS NOT NULL GROUP BY COALESCE(embedding_model, 'unknown')",
            nativeQuery = true)
    List<Object[]> countEmbeddingsByModel();

    @Query(
            value = "SELECT id FROM events "
                    + "WHERE embedding IS NULL OR embedding_model IS NULL OR embedding_model <> :model "
                    + "ORDER BY id ASC",
            nativeQuery = true)
    List<Long> findEventIdsNeedingEmbedding(@Param("model") String model);
}
