package ua.garage.lelviv.authorization.config;

import java.util.List;
import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties(prefix = "app.security")
public record PublicEndpointsProperties(List<String> publicEndpoints) {
    public PublicEndpointsProperties {
        if (publicEndpoints == null) {
            publicEndpoints = List.of();
        }
    }
}
