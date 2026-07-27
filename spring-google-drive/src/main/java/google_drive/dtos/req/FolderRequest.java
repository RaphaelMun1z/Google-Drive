package google_drive.dtos.req;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record FolderRequest(@NotBlank @Size(max = 255) String name, String parentFolderId) {
}
