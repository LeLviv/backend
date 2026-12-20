package ua.garage.lelviv.events.services;

import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionTemplate;
import org.springframework.web.multipart.MultipartFile;
import ua.garage.lelviv.events.EventSpecification;
import ua.garage.lelviv.events.entities.*;
import ua.garage.lelviv.events.exception.BadEventRequestException;
import ua.garage.lelviv.events.exception.EventNotFoundException;
import ua.garage.lelviv.storage.FileUploadService;
import ua.garage.lelviv.storage.StorageProperties;

@Slf4j
@Service
@RequiredArgsConstructor
public class EventService {

    private final StorageProperties properties;
    private final EventRepository eventRepository;
    private final FileUploadService fileUploadService;
    private final TransactionTemplate transactionTemplate;
    private final EventEmbeddingService eventEmbeddingService;
    private final EventCategoryService eventCategoryService;

    @Transactional(readOnly = true)
    public Page<EventResponse> getEvents(
            String title,
            String category,
            LocalDateTime from,
            LocalDateTime to,
            boolean freeOnly,
            boolean upcomingOnly,
            int page,
            int size) {
        Specification<Event> spec = EventSpecification.withFilters(title, category, from, to, freeOnly, upcomingOnly);
        Pageable pageable = PageRequest.of(
                page, size, Sort.by("eventStart").ascending().and(Sort.by("id").ascending()));
        return eventRepository.findAll(spec, pageable).map(this::toResponse);
    }

    @Transactional(readOnly = true)
    public EventResponse getEventById(Long id) {
        return toResponse(findEventOrThrow(id));
    }

    public List<EventResponse> searchSimilarEvents(
            String prompt, LocalDateTime from, LocalDateTime to, boolean freeOnly, boolean upcomingOnly, int limit) {
        if (prompt == null || prompt.isBlank() || limit <= 0) {
            return List.of();
        }
        float[] targetVector = eventEmbeddingService.computeEmbedding(prompt);
        return executeSimilarEventsQuery(targetVector, from, to, freeOnly, upcomingOnly, limit);
    }

    @Transactional(readOnly = true)
    public List<EventResponse> searchSimilarEvents(
            float[] targetVector,
            LocalDateTime from,
            LocalDateTime to,
            boolean freeOnly,
            boolean upcomingOnly,
            int limit) {
        if (targetVector == null || targetVector.length == 0 || limit <= 0) {
            return List.of();
        }
        eventRepository.enableHnswIterativeScan();
        String vectorLiteral = toVectorLiteral(targetVector);
        LocalDateTime now = LocalDateTime.now(ZoneOffset.UTC);
        return eventRepository.findSimilarEvents(vectorLiteral, from, to, freeOnly, upcomingOnly, now, limit).stream()
                .map(this::toResponse)
                .toList();
    }

    private List<EventResponse> executeSimilarEventsQuery(
            float[] targetVector,
            LocalDateTime from,
            LocalDateTime to,
            boolean freeOnly,
            boolean upcomingOnly,
            int limit) {
        if (targetVector == null || targetVector.length == 0 || limit <= 0) {
            return List.of();
        }
        return transactionTemplate.execute(status -> {
            eventRepository.enableHnswIterativeScan();
            String vectorLiteral = toVectorLiteral(targetVector);
            LocalDateTime now = LocalDateTime.now(ZoneOffset.UTC);
            return eventRepository
                    .findSimilarEvents(vectorLiteral, from, to, freeOnly, upcomingOnly, now, limit)
                    .stream()
                    .map(this::toResponse)
                    .toList();
        });
    }

    public EventResponse createEvent(EventRequest request, MultipartFile thumbnail) {
        validateDates(request);
        eventCategoryService.validateCategory(request.getCategory());
        Event draft = new Event();
        applyRequest(draft, request);
        final float[] embedding = computeEmbeddingSafely(draft);
        final String thumbnailPath = uploadIfPresent(thumbnail);

        try {
            return transactionTemplate.execute(status -> {
                Event event = new Event();
                applyRequest(event, request);
                event.setThumbnailPath(thumbnailPath);
                Event saved = eventRepository.save(event);
                persistEmbeddingIfPresent(saved.getId(), embedding);
                return toResponse(saved);
            });
        } catch (Exception e) {
            deleteIfPresent(thumbnailPath);
            throw e;
        }
    }

    public EventResponse updateEvent(Long id, EventRequest request, MultipartFile thumbnail) {
        validateDates(request);
        eventCategoryService.validateCategory(request.getCategory());
        if (!eventRepository.existsById(id)) {
            throw new EventNotFoundException(id);
        }

        Event draft = new Event();
        applyRequest(draft, request);
        final float[] embedding = computeEmbeddingSafely(draft);

        String newPath = uploadIfPresent(thumbnail);
        UpdateResult result;
        try {
            result = transactionTemplate.execute(status -> {
                Event event = findEventOrThrow(id);
                String oldPath = event.getThumbnailPath();
                applyRequest(event, request);
                if (newPath != null) {
                    event.setThumbnailPath(newPath);
                }
                Event saved = eventRepository.save(event);
                if (embedding != null && embedding.length > 0) {
                    eventRepository.updateEmbedding(
                            saved.getId(), toVectorLiteral(embedding), eventEmbeddingService.getActiveModel());
                } else {
                    eventRepository.clearEmbedding(saved.getId());
                }
                return new UpdateResult(toResponse(saved), newPath != null ? oldPath : null);
            });
        } catch (Exception e) {
            deleteIfPresent(newPath);
            throw e;
        }
        deleteIfPresent(result.oldPathToDelete());
        return result.response();
    }

    public void deleteEvent(Long id) {
        String thumbnailPath = transactionTemplate.execute(status -> {
            Event event = findEventOrThrow(id);
            String path = event.getThumbnailPath();
            eventRepository.delete(event);
            return path;
        });
        deleteIfPresent(thumbnailPath);
    }

    private Event findEventOrThrow(Long id) {
        return eventRepository.findById(id).orElseThrow(() -> new EventNotFoundException(id));
    }

    private void validateDates(EventRequest request) {
        if (request.getEventEnd() != null && request.getEventEnd().isBefore(request.getEventStart())) {
            throw new BadEventRequestException("Event end time cannot be before start time");
        }
    }

    private void deleteIfPresent(String path) {
        if (path != null && !path.isBlank()) {
            fileUploadService.deleteFile(path);
        }
    }

    private String uploadIfPresent(MultipartFile thumbnail) {
        if (thumbnail == null || thumbnail.isEmpty()) {
            return null;
        }
        return fileUploadService.saveSafeFile(thumbnail, properties.folders().events());
    }

    private EventResponse toResponse(Event event) {
        return new EventResponse(
                event.getId(),
                event.getTitle(),
                event.getHost(),
                event.getCategory(),
                fileUploadService.getFileUrl(event.getThumbnailPath()),
                event.getDescription(),
                event.getCreatedAt(),
                event.getEventStart(),
                event.getEventEnd(),
                event.getLocation(),
                event.getClosestStation(),
                event.getPrice(),
                event.getElectricityGroup(),
                event.getUrl());
    }

    private void applyRequest(Event event, EventRequest request) {
        event.setTitle(request.getTitle());
        event.setHost(request.getHost());
        event.setCategory(request.getCategory());
        event.setDescription(request.getDescription());
        event.setEventStart(request.getEventStart());
        event.setEventEnd(request.getEventEnd());
        event.setLocation(request.getLocation());
        event.setClosestStation(request.getClosestStation());
        event.setPrice(request.getPrice());
        event.setElectricityGroup(request.getElectricityGroup());
        event.setUrl(request.getUrl());
    }

    @Transactional(readOnly = true)
    public EmbeddingStatusResponse getEmbeddingStatus() {
        long totalEvents = eventRepository.count();
        long withEmbedding = eventRepository.countEventsWithEmbedding();
        long withoutEmbedding = Math.max(0L, totalEvents - withEmbedding);
        Map<String, Long> byModel = new LinkedHashMap<>();
        for (Object[] row : eventRepository.countEmbeddingsByModel()) {
            String model = (String) row[0];
            long count = ((Number) row[1]).longValue();
            byModel.put(model, count);
        }
        return new EmbeddingStatusResponse(
                eventEmbeddingService.getActiveProvider(),
                eventEmbeddingService.getActiveModel(),
                eventEmbeddingService.getDimensions(),
                totalEvents,
                withEmbedding,
                withoutEmbedding,
                byModel);
    }

    public EmbeddingRegenerateResponse regenerateAllEmbeddings(int batchSize, long delayMs, boolean onlyOutdated) {
        String activeModel = eventEmbeddingService.getActiveModel();
        int total = 0;
        int updated = 0;
        int failed = 0;

        if (onlyOutdated) {
            List<Long> ids = eventRepository.findEventIdsNeedingEmbedding(activeModel);
            for (int start = 0; start < ids.size(); start += batchSize) {
                List<Long> chunkIds = ids.subList(start, Math.min(start + batchSize, ids.size()));
                List<Event> events = eventRepository.findAllById(chunkIds);
                if (events.isEmpty()) {
                    continue;
                }
                total += events.size();
                if (regenerateBatch(events, activeModel, start / batchSize)) {
                    updated += events.size();
                } else {
                    failed += events.size();
                }
                if (delayMs > 0 && start + batchSize < ids.size() && !sleepSafely(delayMs)) {
                    break;
                }
            }
        } else {
            int pageNumber = 0;
            Page<Event> page;
            do {
                Pageable pageable =
                        PageRequest.of(pageNumber++, batchSize, Sort.by("id").ascending());
                page = eventRepository.findAll(pageable);
                List<Event> events = page.getContent();
                if (events.isEmpty()) {
                    break;
                }
                total += events.size();
                if (regenerateBatch(events, activeModel, pageNumber - 1)) {
                    updated += events.size();
                } else {
                    failed += events.size();
                }
                if (delayMs > 0 && page.hasNext() && !sleepSafely(delayMs)) {
                    break;
                }
            } while (page.hasNext());
        }

        log.info(
                "Regenerated event embeddings (onlyOutdated={}, model={}): total={}, updated={}, failed={}",
                onlyOutdated,
                activeModel,
                total,
                updated,
                failed);
        return new EmbeddingRegenerateResponse(total, updated, failed);
    }

    private boolean regenerateBatch(List<Event> events, String activeModel, int batchIndex) {
        try {
            List<float[]> embeddings = eventEmbeddingService.computeEmbeddings(events);
            transactionTemplate.executeWithoutResult(_ -> {
                for (int i = 0; i < events.size(); i++) {
                    persistEmbeddingIfPresent(events.get(i).getId(), embeddings.get(i), activeModel);
                }
            });
            return true;
        } catch (Exception e) {
            log.warn("Failed to compute embeddings batch (batch={}, size={})", batchIndex, events.size(), e);
            return false;
        }
    }

    private boolean sleepSafely(long delayMs) {
        try {
            Thread.sleep(delayMs);
            return true;
        } catch (InterruptedException ie) {
            Thread.currentThread().interrupt();
            return false;
        }
    }

    private float[] computeEmbeddingSafely(Event event) {
        try {
            return eventEmbeddingService.computeEmbedding(event);
        } catch (Exception e) {
            log.warn("Failed to compute embedding for event '{}', leaving embedding NULL", event.getTitle(), e);
            return null;
        }
    }

    private void persistEmbeddingIfPresent(Long eventId, float[] embedding) {
        persistEmbeddingIfPresent(eventId, embedding, eventEmbeddingService.getActiveModel());
    }

    private void persistEmbeddingIfPresent(Long eventId, float[] embedding, String model) {
        if (embedding != null && embedding.length > 0) {
            eventRepository.updateEmbedding(eventId, toVectorLiteral(embedding), model);
        }
    }

    private static String toVectorLiteral(float[] vector) {
        StringBuilder sb = new StringBuilder("[");
        for (int i = 0; i < vector.length; i++) {
            if (i > 0) {
                sb.append(',');
            }
            sb.append(vector[i]);
        }
        sb.append(']');
        return sb.toString();
    }

    private record UpdateResult(EventResponse response, String oldPathToDelete) {}
}
