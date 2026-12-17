package ua.garage.lelviv.ai.config;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.io.Resource;
import ua.garage.lelviv.ai.entity.AiPrompts;

@Configuration
@EnableConfigurationProperties(AiPromptProperties.class)
public class AiPromptConfig {

    @Bean
    public AiPrompts aiPrompts(AiPromptProperties properties) {
        String dayPlanSystemPrompt = loadPrompt(properties.dayPlanSystem(), "dayPlanSystem");
        return new AiPrompts(dayPlanSystemPrompt);
    }

    private String loadPrompt(Resource resource, String promptName) {
        if (!resource.exists()) {
            throw new IllegalStateException("Prompt resource '%s' not found: %s".formatted(promptName, resource));
        }
        try {
            String content = resource.getContentAsString(StandardCharsets.UTF_8).strip();
            if (content.isEmpty()) {
                throw new IllegalStateException("Prompt resource '%s' is empty: %s".formatted(promptName, resource));
            }
            return content;
        } catch (IOException ex) {
            throw new UncheckedIOException("Failed to read prompt resource '%s'".formatted(promptName), ex);
        }
    }
}
