package google_drive.dtos.req;

import google_drive.entities.enums.PermissionType;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

public record ShareFileRequest(@NotBlank @Email String destinationEmail, @NotNull PermissionType permission) {
}
