package ua.garage.lelviv.userinfo;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record UpdateUsernameRequest(
        @NotBlank(message = "Ім'я не може бути порожнім")
        @Size(min = 2, max = 64, message = "Ім'я повинне містити від 2 до 64 символів")
        String username) {

    public UpdateUsernameRequest {
        if (username != null) {
            username = username.trim();
        }
    }
}
