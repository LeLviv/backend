package ua.garage.lelviv.events.controllers;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;
import ua.garage.lelviv.events.entities.EventRequest;
import ua.garage.lelviv.events.entities.EventResponse;
import ua.garage.lelviv.events.services.EventCategoryService;
import ua.garage.lelviv.events.services.EventService;

@RestController
@RequestMapping("/api/admin/events")
@PreAuthorize("hasAuthority('ADMIN')")
@RequiredArgsConstructor
@Validated
public class EventAdminController {

    private final EventService eventService;
    private final EventCategoryService eventCategoryService;

    @PostMapping(consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public ResponseEntity<EventResponse> createEvent(
            @RequestPart("data") @Valid EventRequest request,
            @RequestPart(value = "thumbnail", required = false) MultipartFile thumbnail) {
        EventResponse created = eventService.createEvent(request, thumbnail);
        return ResponseEntity.status(HttpStatus.CREATED).body(created);
    }

    @PutMapping(value = "/{id}", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public EventResponse updateEvent(
            @PathVariable Long id,
            @RequestPart("data") @Valid EventRequest request,
            @RequestPart(value = "thumbnail", required = false) MultipartFile thumbnail) {
        return eventService.updateEvent(id, request, thumbnail);
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<Void> deleteEvent(@PathVariable Long id) {
        eventService.deleteEvent(id);
        return ResponseEntity.noContent().build();
    }

    @PostMapping("/categories")
    public ResponseEntity<String> addCategory(@RequestParam @NotBlank @Size(max = 256) String name) {
        return ResponseEntity.status(HttpStatus.CREATED).body(eventCategoryService.addCategory(name));
    }

    @DeleteMapping("/categories/{name}")
    public ResponseEntity<Void> removeCategory(@PathVariable @NotBlank @Size(max = 256) String name) {
        eventCategoryService.removeCategory(name);
        return ResponseEntity.noContent().build();
    }
}
