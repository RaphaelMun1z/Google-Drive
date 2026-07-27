package google_drive.repositories;

import google_drive.entities.StoredFile;
import org.springframework.data.mongodb.repository.MongoRepository;

import java.util.List;

public interface StoredFileRepository extends MongoRepository<StoredFile, String> {
    List<StoredFile> findByOwnerIdAndFolderId(String ownerId, String folderId);

    List<StoredFile> findByOwnerIdAndFolderIdIsNull(String ownerId);
}
