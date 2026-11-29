package ua.garage.lelviv.userinfo;

import jakarta.validation.Valid;
import java.security.Principal;
import lombok.RequiredArgsConstructor;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

@RestController
@RequestMapping("/api/v1/userinfo")
@RequiredArgsConstructor
public class UserInfoController {

    private final UserInfoService service;

    @GetMapping
    public ResponseEntity<UserInfoResponse> getUserInfo(Principal principal) {
        return ResponseEntity.ok(service.getUserInfo(principal.getName()));
    }

    @GetMapping("/username")
    public ResponseEntity<String> getUsername(Principal principal) {
        String email = principal.getName();
        return ResponseEntity.ok(service.getUsername(email));
    }

    @PutMapping("/username")
    public ResponseEntity<String> updateUsername(
            @Valid @RequestBody UpdateUsernameRequest request, Principal principal) {
        String email = principal.getName();
        return ResponseEntity.ok(service.updateUsername(email, request.username()));
    }

    @PutMapping(value = "/photo", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public ResponseEntity<PhotoUrlResponse> uploadPhoto(
            @RequestParam("photo") MultipartFile photo, Principal principal) {
        String email = principal.getName();
        return ResponseEntity.ok(new PhotoUrlResponse(service.savePhoto(email, photo)));
    }

    @GetMapping("/photo")
    public ResponseEntity<PhotoUrlResponse> getPhoto(Principal principal) {
        String photoUrl = service.getPhotoUrl(principal.getName());
        if (photoUrl == null) {
            return ResponseEntity.noContent().build();
        }
        return ResponseEntity.ok(new PhotoUrlResponse(photoUrl));
    }
}
