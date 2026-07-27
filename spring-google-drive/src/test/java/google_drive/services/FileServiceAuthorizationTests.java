package google_drive.services;

import google_drive.entities.FileShare;
import google_drive.entities.StoredFile;
import google_drive.entities.User;
import google_drive.entities.enums.PermissionType;
import google_drive.exceptions.BusinessException;
import google_drive.repositories.FileShareRepository;
import google_drive.repositories.FolderRepository;
import google_drive.repositories.StoredFileRepository;
import google_drive.repositories.UserRepository;
import org.junit.jupiter.api.Test;

import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.*;

class FileServiceAuthorizationTests {
    private final StoredFileRepository files = mock(StoredFileRepository.class);
    private final FileShareRepository shares = mock(FileShareRepository.class);
    private final UserRepository users = mock(UserRepository.class);
    private final CloudStorageService storage = mock(CloudStorageService.class);
    private final FileService service = new FileService(files, shares, users, mock(FolderRepository.class), storage);

    @Test
    void ownerCanPreview() {
        StoredFile file = file("owner");
        when(users.existsById("owner")).thenReturn(true);
        when(files.findById("file")).thenReturn(Optional.of(file));
        when(storage.preview(any(), any(), any(), any())).thenReturn(null);
        assertNull(service.preview("file", "owner", null));
    }

    @Test
    void readAndEditSharesCanPreview() {
        StoredFile file = file("owner");
        when(users.existsById("reader")).thenReturn(true);
        when(files.findById("file")).thenReturn(Optional.of(file));
        FileShare share = new FileShare();
        share.setPermission(PermissionType.READ);
        when(shares.findByFileIdAndDestinationUserId("file", "reader")).thenReturn(Optional.of(share));
        when(storage.preview(any(), any(), any(), any())).thenReturn(null);
        service.preview("file", "reader", null);
        share.setPermission(PermissionType.EDIT);
        service.preview("file", "reader", null);
    }

    @Test
    void userWithoutShareIsForbidden() {
        when(users.existsById("other")).thenReturn(true);
        when(files.findById("file")).thenReturn(Optional.of(file("owner")));
        when(shares.findByFileIdAndDestinationUserId("file", "other")).thenReturn(Optional.empty());
        BusinessException exception = assertThrows(BusinessException.class, () -> service.preview("file", "other", null));
        assertEquals(403, exception.getStatus().value());
    }

    @Test
    void missingFileIsNotFound() {
        when(users.existsById("owner")).thenReturn(true);
        when(files.findById("missing")).thenReturn(Optional.empty());
        BusinessException exception = assertThrows(BusinessException.class, () -> service.preview("missing", "owner", null));
        assertEquals(404, exception.getStatus().value());
    }

    @Test
    void missingAuthenticatedUserIsUnauthorized() {
        when(users.existsById("gone")).thenReturn(false);
        BusinessException exception = assertThrows(BusinessException.class, () -> service.preview("file", "gone", null));
        assertEquals(401, exception.getStatus().value());
        verifyNoInteractions(files, shares);
    }

    @Test
    void shareForAnotherFileDoesNotGrantAccess() {
        when(users.existsById("other")).thenReturn(true);
        when(files.findById("file")).thenReturn(Optional.of(file("owner")));
        FileShare unrelated = new FileShare();
        unrelated.setFileId("different");
        unrelated.setPermission(PermissionType.READ);
        when(shares.findByFileIdAndDestinationUserId("file", "other")).thenReturn(Optional.empty());
        assertEquals(403, assertThrows(BusinessException.class, () -> service.preview("file", "other", null)).getStatus().value());
    }

    private StoredFile file(String owner) {
        StoredFile file = new StoredFile();
        file.setId("file");
        file.setOwnerId(owner);
        file.setStoragePath("https://res.cloudinary.com/cloud/raw/upload/file");
        return file;
    }
}
