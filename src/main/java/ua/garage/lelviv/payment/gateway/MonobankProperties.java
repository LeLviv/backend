package ua.garage.lelviv.payment.gateway;


import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties(prefix = "app.payment.monobank")
public record MonobankProperties(
        String baseUrl,
        String token,
        String redirectUrl,
        String webhookUrl
) {

}
