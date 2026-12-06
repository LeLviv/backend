package ua.garage.lelviv.payment.gateway;

public record GatewayInvoiceResult(
        String externalInvoiceId,
        String checkoutUrl
) {
}
