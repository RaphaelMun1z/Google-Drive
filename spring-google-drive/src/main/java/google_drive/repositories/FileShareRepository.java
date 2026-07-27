package google_drive.repositories;

import google_drive.entities.FileShare;
import org.springframework.data.mongodb.repository.MongoRepository;

import java.util.List;
import java.util.Optional;

public interface FileShareRepository extends MongoRepository<FileShare, String> {
    Optional<FileShare> findByFileIdAndDestinationUserId(String fileId, String destinationUserId);

    List<FileShare> findByDestinationUserId(String destinationUserId);

    void deleteByFileId(String fileId);
}
