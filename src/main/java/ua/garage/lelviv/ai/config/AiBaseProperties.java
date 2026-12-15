package ua.garage.lelviv.ai.config;

import java.time.Duration;
import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties("app.ai.base")
public record AiBaseProperties(Duration streamTimeout) {}
