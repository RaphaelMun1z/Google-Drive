package google_drive.dtos.res;

import google_drive.entities.Folder;

import java.time.Instant;

public record FolderResponse(String id, String name, String parentFolderId, Instant createdAt) {
    public static FolderResponse from(Folder folder) {
        return new FolderResponse(folder.getId(), folder.getName(), folder.getParentFolderId(), folder.getCreatedAt());
    }
}
