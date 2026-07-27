package google_drive.services;

import google_drive.dtos.req.FolderRequest;
import google_drive.dtos.res.FolderResponse;
import google_drive.entities.Folder;
import google_drive.exceptions.BusinessException;
import google_drive.repositories.FolderRepository;
import google_drive.repositories.StoredFileRepository;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;

import java.time.Instant;
import java.util.List;

@Service
public class FolderService {
    private final FolderRepository folderRepository;
    private final StoredFileRepository fileRepository;

    public FolderService(FolderRepository folderRepository, StoredFileRepository fileRepository) {
        this.folderRepository = folderRepository;
        this.fileRepository = fileRepository;
    }

    public FolderResponse create(FolderRequest request, String userId) {
        validateParent(request.parentFolderId(), userId);
        Folder folder = new Folder();
        folder.setName(request.name().trim());
        folder.setOwnerId(userId);
        folder.setParentFolderId(request.parentFolderId());
        folder.setCreatedAt(Instant.now());
        return FolderResponse.from(folderRepository.save(folder));
    }

    public List<FolderResponse> list(String parentFolderId, String userId) {
        List<Folder> folders = parentFolderId == null
            ? folderRepository.findByOwnerIdAndParentFolderIdIsNull(userId)
            : folderRepository.findByOwnerIdAndParentFolderId(userId, parentFolderId);
        return folders.stream().map(FolderResponse::from).toList();
    }

    public FolderResponse rename(String id, String name, String userId) {
        Folder folder = ownedFolder(id, userId);
        folder.setName(name.trim());
        return FolderResponse.from(folderRepository.save(folder));
    }

    public void delete(String id, String userId) {
        Folder folder = ownedFolder(id, userId);
        if (folderRepository.existsByParentFolderId(id) || !fileRepository.findByOwnerIdAndFolderId(userId, id).isEmpty()) {
            throw new BusinessException(HttpStatus.CONFLICT, "A pasta deve estar vazia para ser excluída");
        }
        folderRepository.delete(folder);
    }

    private void validateParent(String parentFolderId, String userId) {
        if (parentFolderId != null) {
            ownedFolder(parentFolderId, userId);
        }
    }

    private Folder ownedFolder(String id, String userId) {
        Folder folder = folderRepository.findById(id).orElseThrow(() -> new BusinessException(HttpStatus.NOT_FOUND, "Pasta não encontrada"));
        if (!folder.getOwnerId().equals(userId)) {
            throw new BusinessException(HttpStatus.FORBIDDEN, "Acesso negado à pasta");
        }
        return folder;
    }
}
