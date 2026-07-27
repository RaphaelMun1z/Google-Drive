package google_drive.dtos.res;

import google_drive.entities.StoredFile;

import java.time.Instant;

public record FileResponse(String id, String name, String mimeType, long size, String ownerId, String folderId,
                           Instant uploadedAt) {
    public static FileResponse from(StoredFile file) {
        return new FileResponse(file.getId(), file.getName(), file.getMimeType(), file.getSize(), file.getOwnerId(), file.getFolderId(), file.getUploadedAt());
    }
}
