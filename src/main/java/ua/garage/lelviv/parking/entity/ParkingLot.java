package ua.garage.lelviv.parking.entity;

import jakarta.persistence.*;
import lombok.*;

@AllArgsConstructor
@NoArgsConstructor
@Getter
@Setter
@Builder
@Entity
@Table(name = "parking_lots")
public class ParkingLot {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "external_uid", nullable = false, unique = true, length = 32)
    private String externalUid;

    @Column(name = "display_name", nullable = false, unique = true, length = 255)
    private String displayName;

    @Column(nullable = false, length = 160)
    private String street;

    @Column(length = 160)
    private String locator;

    @Column(nullable = false, length = 64)
    private String district;

    @Column(nullable = false)
    private Short zone;

    @Column(name = "hourly_rate_kopiykas", nullable = false)
    private Long hourlyRateKopiykas;

    @Column(name = "opening_hours", nullable = false, length = 64)
    private String openingHours;

    @Column(nullable = false)
    private Double lat;

    @Column(nullable = false)
    private Double lon;

    @Column(name = "total_spots", nullable = false)
    private Integer totalSpots;

    @Column(name = "disabled_spots", nullable = false)
    private Integer disabledSpots;

    @Column(name = "operator_name", nullable = false, length = 255)
    private String operatorName;
}
