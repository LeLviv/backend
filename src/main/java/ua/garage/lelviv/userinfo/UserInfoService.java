package ua.garage.lelviv.userinfo;

import lombok.RequiredArgsConstructor;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;
import ua.garage.lelviv.authorization.entities.User;
import ua.garage.lelviv.authorization.entities.UserRepository;
import ua.garage.lelviv.storage.FileUploadService;
import ua.garage.lelviv.storage.StorageProperties;

@Service
@RequiredArgsConstructor
public class UserInfoService {
    private final UserRepository repository;
    private final FileUploadService fileUploadService;
    private final StorageProperties storageProperties;

    public String getUsername(String email) {
        return findUserByEmail(email).getVisibleName();
    }

    public String updateUsername(String email, String username) {
        User user = findUserByEmail(email);
        user.setVisibleName(username);
        repository.save(user);
        return user.getVisibleName();
    }

    public String savePhoto(String email, MultipartFile photo) {
        User user = findUserByEmail(email);
        String oldPhotoPath = user.getPhotoPath();
        String newPhotoPath = fileUploadService.saveSafeFile(
                photo, storageProperties.folders().users());

        try {
            user.setPhotoPath(newPhotoPath);
            repository.save(user);
        } catch (Exception e) {
            fileUploadService.deleteFile(newPhotoPath);
            throw e;
        }

        if (oldPhotoPath != null && !oldPhotoPath.isBlank()) {
            fileUploadService.deleteFile(oldPhotoPath);
        }

        return fileUploadService.getPresignedUrl(newPhotoPath, storageProperties.presignedUrlTtl());
    }

    public UserInfoResponse getUserInfo(String email) {
        User user = findUserByEmail(email);
        String photoUrl = fileUploadService.getPresignedUrl(user.getPhotoPath(), storageProperties.presignedUrlTtl());
        return new UserInfoResponse(user.getVisibleName(), photoUrl);
    }

    public String getPhotoUrl(String email) {
        User user = findUserByEmail(email);
        return fileUploadService.getPresignedUrl(user.getPhotoPath(), storageProperties.presignedUrlTtl());
    }

    private User findUserByEmail(String email) {
        return repository
                .findByEmail(email)
                .orElseThrow(() -> new UsernameNotFoundException("Такого користувача не знайдено"));
    }
}
