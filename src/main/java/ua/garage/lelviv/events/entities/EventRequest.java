package ua.garage.lelviv.events.entities;

import jakarta.validation.Valid;
import jakarta.validation.constraints.*;
import java.time.LocalDateTime;
import lombok.*;

@Data
@Builder
@AllArgsConstructor
@NoArgsConstructor
@Valid
public class EventRequest {
    @NotBlank(message = "Title is required")
    @Size(max = 256)
    private String title;

    @NotBlank(message = "Host is required")
    @Size(max = 256)
    private String host;

    @Size(max = 256)
    private String category;

    @Size(max = 4096)
    private String description;

    @NotNull(message = "Event start time is required")
    private LocalDateTime eventStart;

    private LocalDateTime eventEnd;

    @NotBlank(message = "Location is required")
    @Size(max = 512)
    private String location;

    @Size(max = 256)
    private String closestStation;

    @NotNull(message = "Price is required")
    @PositiveOrZero(message = "Price cannot be negative")
    private Integer price;

    @Size(max = 3)
    @Pattern(regexp = "^[1-6]\\.[12]$", message = "Electricity group must be one of 1.1, 1.2, ..., 6.2")
    private String electricityGroup;

    @Size(max = 512)
    private String url;
}
