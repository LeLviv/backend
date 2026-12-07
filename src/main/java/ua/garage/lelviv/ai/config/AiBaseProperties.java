package ua.garage.lelviv.ai.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

import java.time.Duration;

@ConfigurationProperties("app.ai.base")
public record AiBaseProperties(Duration streamTimeout) {
}
