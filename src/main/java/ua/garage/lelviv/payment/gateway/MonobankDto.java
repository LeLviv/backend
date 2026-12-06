package ua.garage.lelviv.payment.gateway;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.annotation.JsonInclude;

import java.time.Instant;

public final class MonobankDto {

    private MonobankDto() {}

    @JsonInclude(JsonInclude.Include.NON_NULL)
    public record CreateInvoiceRequest(
            Long amount,
            Integer ccy,
            MerchantPaymInfo merchantPaymInfo,
            String redirectUrl,
            String webHookUrl
    ){}

    public record MerchantPaymInfo(
            String reference,
            String destination
    ){}

    public record CreateInvoiceResponse(
            String invoiceId,
            String pageUrl
    ) {}

    public record InvoiceStatusResponse(
            String invoiceId,
            String status
    ){}

    public record PubKeyResponse(
            String key
    ) {}

    @JsonIgnoreProperties(ignoreUnknown = true)
    public record WebhookPayload(
            String invoiceId,
            String status,
            Long amount,
            Integer ccy,
            Instant modifiedDate,
            String reference,
            String failureReason
    ) {}
}
