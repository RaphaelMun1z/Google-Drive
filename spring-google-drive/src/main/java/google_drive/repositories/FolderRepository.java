package google_drive.repositories;

import google_drive.entities.Folder;
import org.springframework.data.mongodb.repository.MongoRepository;

import java.util.List;

public interface FolderRepository extends MongoRepository<Folder, String> {
    List<Folder> findByOwnerIdAndParentFolderId(String ownerId, String parentFolderId);

    List<Folder> findByOwnerIdAndParentFolderIdIsNull(String ownerId);

    boolean existsByParentFolderId(String parentFolderId);
}
