package ua.garage.lelviv.payment.gateway;

import java.time.Duration;
import java.util.UUID;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.http.MediaType;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;
import ua.garage.lelviv.payment.dto.PaymentStatus;

@Component
@ConditionalOnProperty(name = "app.payment.provider", havingValue = "monobank")
public class MonobankGateway implements PaymentGateway {

    private final RestClient restClient;
    private final MonobankProperties properties;

    public MonobankGateway(MonobankProperties properties) {
        if (properties.token() == null || properties.token().isBlank()) {
            throw new IllegalStateException("MONOBANK_TOKEN is required when app.payment.provider=monobank");
        }

        this.properties = properties;

        var requestFactory = new SimpleClientHttpRequestFactory();
        requestFactory.setConnectTimeout(Duration.ofSeconds(5));
        requestFactory.setReadTimeout(Duration.ofSeconds(10));

        this.restClient = RestClient.builder()
                .requestFactory(requestFactory)
                .baseUrl(properties.baseUrl())
                .defaultHeader("X-Token", properties.token())
                .build();
    }

    @Override
    public GatewayInvoiceResult createInvoice(UUID paymentId, Long amountKopiyok, String description) {
        String webHookUrl =
                (properties.webhookUrl() != null && !properties.webhookUrl().isBlank())
                        ? properties.webhookUrl()
                        : null;

        var request = new MonobankDto.CreateInvoiceRequest(
                amountKopiyok,
                980,
                new MonobankDto.MerchantPaymInfo(paymentId.toString(), description),
                properties.redirectUrl() + "?paymentId=" + paymentId,
                webHookUrl);

        var response = restClient
                .post()
                .uri("/api/merchant/invoice/create")
                .contentType(MediaType.APPLICATION_JSON)
                .body(request)
                .retrieve()
                .body(MonobankDto.CreateInvoiceResponse.class);

        if (response == null || response.invoiceId() == null || response.pageUrl() == null) {
            throw new IllegalStateException("Monobank returned empty invoice response");
        }

        return new GatewayInvoiceResult(response.invoiceId(), response.pageUrl());
    }

    @Override
    public PaymentStatus getInvoiceStatus(String externalInvoiceId) {
        var response = restClient
                .get()
                .uri(uriBuilder -> uriBuilder
                        .path("/api/merchant/invoice/status")
                        .queryParam("invoiceId", externalInvoiceId)
                        .build())
                .retrieve()
                .body(MonobankDto.InvoiceStatusResponse.class);

        if (response == null || response.status() == null) {
            throw new IllegalStateException("Monobank returned empty status response");
        }

        return mapStatus(response.status());
    }

    public static PaymentStatus mapStatus(String monoStatus) {
        return switch (monoStatus) {
            case "created" -> PaymentStatus.PENDING;
            case "processing", "hold" -> PaymentStatus.PROCESSING;
            case "success" -> PaymentStatus.SUCCESS;
            case "failure" -> PaymentStatus.FAILURE;
            case "expired" -> PaymentStatus.EXPIRED;
            case "reversed" -> PaymentStatus.REVERSED;
            default -> throw new IllegalArgumentException("Unknown monobank status: " + monoStatus);
        };
    }
}
