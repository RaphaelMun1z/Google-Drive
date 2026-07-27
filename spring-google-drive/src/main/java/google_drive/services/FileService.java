package google_drive.services;

import google_drive.dtos.req.ShareFileRequest;
import google_drive.dtos.res.FileResponse;
import google_drive.dtos.res.PreviewResource;
import google_drive.entities.FileShare;
import google_drive.entities.StoredFile;
import google_drive.entities.User;
import google_drive.entities.enums.PermissionType;
import google_drive.exceptions.BusinessException;
import google_drive.repositories.FileShareRepository;
import google_drive.repositories.FolderRepository;
import google_drive.repositories.StoredFileRepository;
import google_drive.repositories.UserRepository;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;

import java.time.Instant;
import java.util.List;

@Service
public class FileService {
    private final StoredFileRepository fileRepository;
    private final FileShareRepository shareRepository;
    private final UserRepository userRepository;
    private final FolderRepository folderRepository;
    private final CloudStorageService storageService;

    public FileService(StoredFileRepository fileRepository, FileShareRepository shareRepository, UserRepository userRepository, FolderRepository folderRepository, CloudStorageService storageService) {
        this.fileRepository = fileRepository;
        this.shareRepository = shareRepository;
        this.userRepository = userRepository;
        this.folderRepository = folderRepository;
        this.storageService = storageService;
    }

    public FileResponse upload(MultipartFile multipartFile, String folderId, String userId) {
        if (multipartFile.isEmpty()) {
            throw new BusinessException(HttpStatus.BAD_REQUEST, "Arquivo vazio");
        }
        if (folderId != null) {
            var folder = folderRepository.findById(folderId).orElseThrow(() -> new BusinessException(HttpStatus.NOT_FOUND, "Pasta não encontrada"));
            if (!folder.getOwnerId().equals(userId)) {
                throw new BusinessException(HttpStatus.FORBIDDEN, "Acesso negado à pasta");
            }
        }
        CloudStorageService.UploadResult uploaded = storageService.upload(multipartFile);
        StoredFile file = new StoredFile();
        file.setName(multipartFile.getOriginalFilename() == null ? "arquivo" : multipartFile.getOriginalFilename());
        file.setMimeType(multipartFile.getContentType() == null ? "application/octet-stream" : multipartFile.getContentType());
        file.setSize(multipartFile.getSize());
        file.setStoragePath(uploaded.url());
        file.setPublicId(uploaded.publicId());
        file.setOwnerId(userId);
        file.setFolderId(folderId);
        file.setUploadedAt(Instant.now());
        return FileResponse.from(fileRepository.save(file));
    }

    public List<FileResponse> listOwned(String folderId, String userId) {
        List<StoredFile> files = folderId == null ? fileRepository.findByOwnerIdAndFolderIdIsNull(userId) : fileRepository.findByOwnerIdAndFolderId(userId, folderId);
        return files.stream().map(FileResponse::from).toList();
    }

    public List<FileResponse> listShared(String userId) {
        return shareRepository.findByDestinationUserId(userId).stream()
            .map(FileShare::getFileId)
            .map(fileRepository::findById)
            .flatMap(java.util.Optional::stream)
            .map(FileResponse::from)
            .toList();
    }

    public DownloadedFile download(String id, String userId) {
        StoredFile file = findAccessible(id, userId, PermissionType.READ);
        return new DownloadedFile(file.getName(), file.getMimeType(), storageService.download(file.getStoragePath()));
    }

    public PreviewResource preview(String id, String userId, String range) {
        StoredFile file = findAccessible(id, userId, PermissionType.READ);
        return storageService.preview(file.getStoragePath(), file.getMimeType(), file.getName(), range);
    }

    public FileResponse rename(String id, String name, String userId) {
        StoredFile file = findAccessible(id, userId, PermissionType.EDIT);
        file.setName(name.trim());
        return FileResponse.from(fileRepository.save(file));
    }

    public void delete(String id, String userId) {
        StoredFile file = fileRepository.findById(id).orElseThrow(() -> new BusinessException(HttpStatus.NOT_FOUND, "Arquivo não encontrado"));
        if (!file.getOwnerId().equals(userId)) {
            throw new BusinessException(HttpStatus.FORBIDDEN, "Apenas o proprietário pode excluir o arquivo");
        }
        storageService.delete(file.getPublicId(), file.getStoragePath(), file.getMimeType());
        shareRepository.deleteByFileId(file.getId());
        fileRepository.delete(file);
    }

    public void share(String id, ShareFileRequest request, String userId) {
        StoredFile file = fileRepository.findById(id).orElseThrow(() -> new BusinessException(HttpStatus.NOT_FOUND, "Arquivo não encontrado"));
        if (!file.getOwnerId().equals(userId)) {
            throw new BusinessException(HttpStatus.FORBIDDEN, "Apenas o proprietário pode compartilhar o arquivo");
        }
        User destination = userRepository.findByEmail(request.destinationEmail().trim().toLowerCase())
            .orElseThrow(() -> new BusinessException(HttpStatus.NOT_FOUND, "Usuário de destino não encontrado"));
        if (destination.getId().equals(userId)) {
            throw new BusinessException(HttpStatus.BAD_REQUEST, "O arquivo já pertence ao usuário informado");
        }
        FileShare share = shareRepository.findByFileIdAndDestinationUserId(id, destination.getId()).orElseGet(FileShare::new);
        share.setFileId(id);
        share.setSourceUserId(userId);
        share.setDestinationUserId(destination.getId());
        share.setPermission(request.permission());
        shareRepository.save(share);
    }

    private StoredFile findAccessible(String id, String userId, PermissionType required) {
        if (!userRepository.existsById(userId)) {
            throw new BusinessException(HttpStatus.UNAUTHORIZED, "Usuário autenticado não encontrado");
        }
        StoredFile file = fileRepository.findById(id).orElseThrow(() -> new BusinessException(HttpStatus.NOT_FOUND, "Arquivo não encontrado"));
        if (file.getOwnerId().equals(userId)) {
            return file;
        }
        FileShare share = shareRepository.findByFileIdAndDestinationUserId(id, userId)
            .orElseThrow(() -> new BusinessException(HttpStatus.FORBIDDEN, "Acesso negado ao arquivo"));
        boolean canRead = share.getPermission() == PermissionType.READ || share.getPermission() == PermissionType.EDIT;
        if (!canRead || required == PermissionType.EDIT && share.getPermission() != PermissionType.EDIT) {
            throw new BusinessException(HttpStatus.FORBIDDEN, "Permissão de edição necessária");
        }
        return file;
    }

    public record DownloadedFile(String name, String mimeType, byte[] content) {
    }
}
