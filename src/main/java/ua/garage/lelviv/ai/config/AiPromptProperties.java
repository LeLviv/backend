package ua.garage.lelviv.ai.config;

import jakarta.validation.constraints.NotNull;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.core.io.Resource;
import org.springframework.validation.annotation.Validated;

@Validated
@ConfigurationProperties(prefix = "app.ai.prompts")
public record AiPromptProperties(@NotNull Resource dayPlanSystem) {}
