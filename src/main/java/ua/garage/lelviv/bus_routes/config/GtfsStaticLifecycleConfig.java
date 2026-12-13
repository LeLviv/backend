package ua.garage.lelviv.bus_routes.config;

import java.io.IOException;
import java.net.URI;
import java.nio.file.Path;
import java.time.Instant;
import java.util.Optional;
import java.util.concurrent.atomic.AtomicReference;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.event.EventListener;
import org.springframework.core.io.Resource;
import org.springframework.scheduling.annotation.EnableScheduling;
import org.springframework.scheduling.annotation.Scheduled;
import ua.garage.lelviv.bus_routes.catalog.GtfsStaticCatalogService;
import ua.garage.lelviv.bus_routes.service.GtfsStaticDownloader;

@Slf4j
@Configuration
@EnableScheduling
@EnableConfigurationProperties(GtfsStaticProperties.class)
@RequiredArgsConstructor
public class GtfsStaticLifecycleConfig {

    private final GtfsStaticCatalogService catalogService;
    private final GtfsStaticDownloader downloader;
    private final GtfsStaticProperties properties;
    private final AtomicReference<Instant> lastLoadedModifiedTime = new AtomicReference<>();

    @EventListener(ApplicationReadyEvent.class)
    public void onApplicationReady() {
        try {
            refreshArchive(true);
        } catch (Exception ex) {
            if (properties.failFastOnStartup()) {
                throw new IllegalStateException("Failed to initialize GTFS static catalog on startup", ex);
            }
            log.error("Failed to initialize GTFS static catalog on startup", ex);
        }
    }

    @Scheduled(
            fixedDelayString = "${gtfs.static.refresh-interval:12h}",
            initialDelayString = "${gtfs.static.initial-delay:15s}")
    public void scheduledRefresh() {
        try {
            refreshArchive(false);
        } catch (Exception ex) {
            log.error("Scheduled GTFS static refresh failed", ex);
        }
    }

    private void refreshArchive(boolean force) throws IOException {
        String downloadUrl = properties.downloadUrl();
        Resource targetResource = properties.archive();

        if (downloadUrl != null) {
            Path targetPath = resolveTargetPath(targetResource);
            targetResource = downloader.downloadToFile(URI.create(downloadUrl), targetPath);
        }

        if (targetResource == null || !targetResource.exists()) {
            String desc = targetResource != null ? targetResource.getDescription() : "null";
            throw new IOException("GTFS static archive does not exist: " + desc);
        }

        Optional<Instant> currentModified = tryGetLastModified(targetResource);
        Instant previous = lastLoadedModifiedTime.get();

        if (!force
                && currentModified.isPresent()
                && previous != null
                && !currentModified.get().isAfter(previous)) {
            log.debug("GTFS static archive unchanged ({}), skipping reload", targetResource.getDescription());
            return;
        }

        catalogService.loadFromZip(targetResource);
        currentModified.ifPresent(lastLoadedModifiedTime::set);
        log.info("Loaded GTFS static archive from {}", targetResource.getDescription());
    }

    private Path resolveTargetPath(Resource targetResource) throws IOException {
        if (targetResource != null && targetResource.isFile()) {
            return targetResource.getFile().toPath();
        }
        Path fallback = Path.of(System.getProperty("java.io.tmpdir"), "gtfs-static", "static.zip");
        log.warn(
                "Target archive is not a writable file ({}); downloading to {}",
                targetResource != null ? targetResource.getDescription() : "null",
                fallback);
        return fallback;
    }

    private Optional<Instant> tryGetLastModified(Resource resource) {
        try {
            long millis = resource.lastModified();
            return millis > 0 ? Optional.of(Instant.ofEpochMilli(millis)) : Optional.empty();
        } catch (IOException ex) {
            return Optional.empty();
        }
    }
}
