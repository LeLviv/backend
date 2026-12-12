package ua.garage.lelviv.bus_routes.config;

import java.time.Duration;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;

@ConfigurationProperties(prefix = "app.vehicle.base")
public record VehicleBaseProperties(@DefaultValue("15s") Duration maxStaleAge) {}
