package ua.garage.lelviv.vehicle.service;

import java.util.List;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;
import ua.garage.lelviv.vehicle.dto.AddVehicleRequest;
import ua.garage.lelviv.vehicle.dto.VehicleResponse;
import ua.garage.lelviv.vehicle.entity.UserVehicle;
import ua.garage.lelviv.vehicle.repository.UserVehicleRepository;
import ua.garage.lelviv.vehicle.util.LicensePlateNormalizer;

@Service
@RequiredArgsConstructor
public class UserVehicleService {

    private static final int MAX_VEHICLES_PER_USER = 10;

    private final UserVehicleRepository vehicleRepository;

    @Transactional(readOnly = true)
    public List<VehicleResponse> getUserVehicles(Long userId) {
        return vehicleRepository.findAllByUserIdOrderByCreatedAtDesc(userId).stream()
                .map(this::toResponse)
                .toList();
    }

    @Transactional
    public VehicleResponse addVehicle(Long userId, AddVehicleRequest request) {
        String normalizeLicensePlate = normalizePlateOrThrow(request.licensePlate());

        if (vehicleRepository.existsByUserIdAndLicensePlate(userId, normalizeLicensePlate)) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Vehicle with this license plate already exists");
        }

        if (vehicleRepository.countByUserId(userId) >= MAX_VEHICLES_PER_USER) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST, "Maximum limit of " + MAX_VEHICLES_PER_USER + " vehicles reached");
        }

        UserVehicle vehicle = UserVehicle.builder()
                .label(normalizeLabel(request.label()))
                .userId(userId)
                .licensePlate(normalizeLicensePlate)
                .build();

        try {
            UserVehicle saved = vehicleRepository.saveAndFlush(vehicle);
            return toResponse(saved);
        } catch (DataIntegrityViolationException ex) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Vehicle with this license plate already exists");
        }
    }

    @Transactional
    public void deleteVehicle(UUID vehicleId, Long userId) {
        UserVehicle vehicle = vehicleRepository
                .findByIdAndUserId(vehicleId, userId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Vehicle not found"));

        vehicleRepository.delete(vehicle);
    }

    @Transactional(readOnly = true)
    public List<String> getUserLicensePlates(Long userId) {
        return vehicleRepository.findAllByUserIdOrderByCreatedAtDesc(userId).stream()
                .map(UserVehicle::getLicensePlate)
                .toList();
    }

    private String normalizePlateOrThrow(String rawPlate) {
        try {
            return LicensePlateNormalizer.normalize(rawPlate);
        } catch (IllegalArgumentException ex) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, ex.getMessage());
        }
    }

    private String normalizeLabel(String rawLabel) {
        if (rawLabel == null || rawLabel.isBlank()) {
            return null;
        } else {
            return rawLabel.trim();
        }
    }

    private VehicleResponse toResponse(UserVehicle vehicle) {
        return new VehicleResponse(
                vehicle.getId(), vehicle.getLicensePlate(), vehicle.getLabel(), vehicle.getCreatedAt());
    }
}
