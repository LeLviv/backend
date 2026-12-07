package ua.garage.lelviv.outages.client;

import java.io.IOException;
import java.io.InputStream;
import java.util.zip.GZIPInputStream;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpHeaders;
import org.springframework.http.client.ClientHttpResponse;

@Slf4j
final class LoeHttpResponseUtils {

    private LoeHttpResponseUtils() {}

    static InputStream unwrapContentEncoding(ClientHttpResponse response) throws IOException {
        String contentEncoding = response.getHeaders().getFirst(HttpHeaders.CONTENT_ENCODING);
        InputStream body = response.getBody();
        if (contentEncoding != null && contentEncoding.toLowerCase().contains("gzip")) {
            log.debug("Decompressing gzip LOE API response stream");
            return new GZIPInputStream(body);
        }
        return body;
    }
}
