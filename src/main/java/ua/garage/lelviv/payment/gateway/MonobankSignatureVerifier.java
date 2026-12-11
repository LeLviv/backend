package ua.garage.lelviv.payment.gateway;

import java.nio.charset.StandardCharsets;
import java.security.KeyFactory;
import java.security.PublicKey;
import java.security.Signature;
import java.security.spec.X509EncodedKeySpec;
import java.time.Duration;
import java.time.Instant;
import java.util.Base64;
import java.util.concurrent.locks.ReentrantLock;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;

@Slf4j
@Component
@ConditionalOnProperty(name = "app.payment.provider", havingValue = "monobank")
public class MonobankSignatureVerifier {

    private static final Duration REFRESH_COOLDOWN = Duration.ofMinutes(1);

    private final RestClient restClient;
    private final ReentrantLock keyLock = new ReentrantLock();
    private volatile PublicKey cachedPublicKey;
    private volatile Instant lastRefreshAt = Instant.EPOCH;

    public MonobankSignatureVerifier(MonobankProperties properties) {
        var requestFactory = new SimpleClientHttpRequestFactory();
        requestFactory.setConnectTimeout(Duration.ofSeconds(5));
        requestFactory.setReadTimeout(Duration.ofSeconds(10));

        this.restClient = RestClient.builder()
                .requestFactory(requestFactory)
                .baseUrl(properties.baseUrl())
                .defaultHeader("X-Token", properties.token())
                .build();
    }

    public boolean verify(byte[] rawBody, String xSignHeader) {
        if (rawBody == null || xSignHeader == null || xSignHeader.isBlank()) {
            return false;
        }

        PublicKey key = getPublicKey();
        if (verifyWithKey(rawBody, xSignHeader, key)) {
            return true;
        }

        PublicKey refreshedKey = refreshPublicKeyIfAllowed();
        if (refreshedKey != null && refreshedKey != key) {
            return verifyWithKey(rawBody, xSignHeader, refreshedKey);
        }

        return false;
    }

    private boolean verifyWithKey(byte[] rawBody, String xSignHeader, PublicKey key) {
        try {
            byte[] signatureBytes = Base64.getDecoder().decode(xSignHeader.trim());
            Signature signature = Signature.getInstance("SHA256withECDSA");
            signature.initVerify(key);
            signature.update(rawBody);
            return signature.verify(signatureBytes);
        } catch (Exception ex) {
            log.warn("Failed to verify monobank webhook signature: {}", ex.getMessage());
            return false;
        }
    }

    private PublicKey getPublicKey() {
        PublicKey key = cachedPublicKey;
        if (key != null) {
            return key;
        }
        keyLock.lock();
        try {
            if (cachedPublicKey != null) {
                return cachedPublicKey;
            }
            return fetchAndCachePublicKey();
        } finally {
            keyLock.unlock();
        }
    }

    private PublicKey refreshPublicKeyIfAllowed() {
        if (Instant.now().isBefore(lastRefreshAt.plus(REFRESH_COOLDOWN))) {
            return cachedPublicKey;
        }
        keyLock.lock();
        try {
            if (Instant.now().isBefore(lastRefreshAt.plus(REFRESH_COOLDOWN))) {
                return cachedPublicKey;
            }
            return fetchAndCachePublicKey();
        } finally {
            keyLock.unlock();
        }
    }

    private PublicKey fetchAndCachePublicKey() {
        var response = restClient.get().uri("/api/merchant/pubkey").retrieve().body(MonobankDto.PubKeyResponse.class);

        if (response == null || response.key() == null || response.key().isBlank()) {
            throw new IllegalStateException("Monobank returned empty public key");
        }

        try {
            String pem = new String(Base64.getDecoder().decode(response.key()), StandardCharsets.UTF_8);
            String base64Der = pem.replace("-----BEGIN PUBLIC KEY-----", "")
                    .replace("-----END PUBLIC KEY-----", "")
                    .replaceAll("\\s+", "");

            byte[] derBytes = Base64.getDecoder().decode(base64Der);
            PublicKey publicKey = KeyFactory.getInstance("EC").generatePublic(new X509EncodedKeySpec(derBytes));

            this.cachedPublicKey = publicKey;
            this.lastRefreshAt = Instant.now();
            log.info("Loaded Monobank webhook public key");
            return publicKey;
        } catch (Exception ex) {
            throw new IllegalStateException("Failed to parse Monobank public key", ex);
        }
    }
}
