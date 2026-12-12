package ua.garage.lelviv.bus_routes.service;

import java.io.IOException;
import java.io.InputStream;
import java.net.URI;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.core.io.FileSystemResource;
import org.springframework.core.io.Resource;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;

@Component
@RequiredArgsConstructor
public class GtfsStaticDownloader {

    @Qualifier("gtfsStaticRestClient")
    private final RestClient restClient;

    public Resource downloadToFile(URI downloadUri, Path targetFile) throws IOException {
        Path parent = targetFile.toAbsolutePath().getParent();
        if (parent != null) {
            Files.createDirectories(parent);
        }

        Path tempFile = Files.createTempFile(parent, "static-", ".zip.part");
        try {
            restClient
                    .get()
                    .uri(downloadUri)
                    .accept(MediaType.APPLICATION_OCTET_STREAM, MediaType.ALL)
                    .exchange((_, response) -> {
                        if (!response.getStatusCode().is2xxSuccessful()) {
                            throw new IOException("HTTP " + response.getStatusCode()
                                    + " when downloading GTFS static archive from " + downloadUri);
                        }
                        try (InputStream body = response.getBody()) {
                            if (body == null) {
                                throw new IOException("Empty response body from " + downloadUri);
                            }
                            Files.copy(body, tempFile, StandardCopyOption.REPLACE_EXISTING);
                        }
                        return null;
                    });

            long size = Files.size(tempFile);
            if (size == 0) {
                throw new IOException("Downloaded GTFS static archive is empty from " + downloadUri);
            }

            try {
                Files.move(tempFile, targetFile, StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE);
            } catch (IOException ex) {
                Files.move(tempFile, targetFile, StandardCopyOption.REPLACE_EXISTING);
            }

            return new FileSystemResource(targetFile);
        } catch (Exception ex) {
            Files.deleteIfExists(tempFile);
            if (ex instanceof IOException ioEx) {
                throw ioEx;
            }
            throw new IOException("Failed to download GTFS static archive from " + downloadUri, ex);
        }
    }
}
