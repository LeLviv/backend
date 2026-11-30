package ua.garage.lelviv.storage;

import jakarta.validation.constraints.NotNull;
import java.time.Duration;
import org.hibernate.validator.constraints.time.DurationMax;
import org.hibernate.validator.constraints.time.DurationMin;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;
import org.springframework.validation.annotation.Validated;

@Validated
@ConfigurationProperties(prefix = "app.storage")
public record StorageProperties(
        @DefaultValue("local") String type,

        @NotNull(message = "presignedUrlTtl must not be null")
        @DurationMin(seconds = 1, message = "presignedUrlTtl must be at least 1 second")
        @DurationMax(days = 7, message = "presignedUrlTtl must not exceed 7 days")
        @DefaultValue("15m")
        Duration presignedUrlTtl,

        @DefaultValue Folders folders) {
    public record Folders(
            @DefaultValue("events") String events,
            @DefaultValue("complaints") String complaints,
            @DefaultValue("users") String users) {}
}
