package google_drive.services;

import com.cloudinary.Cloudinary;
import com.cloudinary.utils.ObjectUtils;
import google_drive.config.CloudinaryProperties;
import google_drive.config.PreviewProperties;
import google_drive.dtos.res.PreviewResource;
import google_drive.exceptions.BusinessException;
import org.springframework.http.HttpStatus;
import org.springframework.http.HttpHeaders;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;

import java.io.Closeable;
import java.io.IOException;
import java.net.URI;
import java.net.URLConnection;
import java.util.Map;
import java.util.Locale;
import java.util.UUID;
import java.util.regex.Pattern;

@Service
public class CloudStorageService {
    private final Cloudinary cloudinary;
    private final CloudinaryProperties properties;
    private final PreviewProperties previewProperties;
    private final StorageHttpClient httpClient;
    private static final Pattern RANGE_PATTERN = Pattern.compile("bytes=\\d*-\\d*");

    public CloudStorageService(Cloudinary cloudinary, CloudinaryProperties properties, PreviewProperties previewProperties, StorageHttpClient httpClient) {
        this.cloudinary = cloudinary;
        this.properties = properties;
        this.previewProperties = previewProperties;
        this.httpClient = httpClient;
    }

    public UploadResult upload(MultipartFile file) {
        try {
            String publicId = properties.folder() + "/" + UUID.randomUUID();
            String mimeType = resolveContentType(null, file.getContentType(), file.getOriginalFilename());
            Map<?, ?> result = cloudinary.uploader().upload(file.getBytes(), ObjectUtils.asMap(
                "public_id", publicId,
                "resource_type", resourceTypeFor(mimeType),
                "use_filename", false,
                "unique_filename", false
            ));
            return new UploadResult(result.get("secure_url").toString(), result.get("public_id").toString());
        } catch (IOException | RuntimeException ex) {
            throw new BusinessException(HttpStatus.BAD_GATEWAY, "Falha ao armazenar o arquivo");
        }
    }

    public byte[] download(String url) {
        try (var input = java.net.URI.create(url).toURL().openStream()) {
            var output = new java.io.ByteArrayOutputStream();
            input.transferTo(output);
            return output.toByteArray();
        } catch (IOException | RuntimeException ex) {
            throw new BusinessException(HttpStatus.BAD_GATEWAY, "Falha ao recuperar o arquivo");
        }
    }

    public PreviewResource preview(String storagePath, String storedMimeType, String fileName, String range) {
        if (range != null && !RANGE_PATTERN.matcher(range.trim()).matches()) {
            throw new BusinessException(HttpStatus.REQUESTED_RANGE_NOT_SATISFIABLE, "Intervalo solicitado inválido");
        }
        URI uri;
        try {
            if (storagePath == null || storagePath.isBlank()) {
                throw new IllegalArgumentException("storage path ausente");
            }
            uri = URI.create(storagePath);
        } catch (IllegalArgumentException ex) {
            throw new BusinessException(HttpStatus.BAD_GATEWAY, "Não foi possível carregar o arquivo armazenado");
        }
        validateStorageUri(uri);
        StorageHttpClient.StorageResponse response = httpClient.fetch(uri, range == null ? null : range.trim());
        int status = response.statusCode();
        if (status != 200 && status != 206 && status != 416) {
            close(response.body());
            HttpStatus mapped = status == 404 ? HttpStatus.NOT_FOUND
                : status >= 500 ? HttpStatus.BAD_GATEWAY : HttpStatus.BAD_GATEWAY;
            throw new BusinessException(mapped, status == 404 ? "Arquivo não encontrado" : "Não foi possível carregar o arquivo armazenado");
        }
        HttpHeaders headers = response.headers();
        String contentType = resolveContentType(headers.getFirst(HttpHeaders.CONTENT_TYPE), storedMimeType, fileName);
        return new PreviewResource(
            status,
            response.body(),
            contentType,
            headers.getFirst(HttpHeaders.CONTENT_LENGTH),
            headers.getFirst(HttpHeaders.CONTENT_RANGE),
            headers.getFirst(HttpHeaders.ACCEPT_RANGES),
            headers.getFirst(HttpHeaders.ETAG),
            headers.getFirst(HttpHeaders.LAST_MODIFIED),
            fileName
        );
    }

    private void close(Closeable closeable) {
        try {
            closeable.close();
        } catch (IOException ignored) {
        }
    }

    private void validateStorageUri(URI uri) {
        String host = uri.getHost();
        boolean validHost = host != null && previewProperties.allowedStorageHosts().stream()
            .map(value -> value.toLowerCase(Locale.ROOT))
            .anyMatch(allowed -> host.equalsIgnoreCase(allowed) || host.toLowerCase(Locale.ROOT).endsWith("." + allowed));
        if (!"https".equalsIgnoreCase(uri.getScheme()) || !validHost || uri.getUserInfo() != null) {
            throw new BusinessException(HttpStatus.BAD_GATEWAY, "Não foi possível carregar o arquivo armazenado");
        }
    }

    public void delete(String publicId) {
        try {
            cloudinary.uploader().destroy(publicId, ObjectUtils.asMap("resource_type", "raw"));
        } catch (IOException | RuntimeException ex) {
            throw new BusinessException(HttpStatus.BAD_GATEWAY, "Falha ao excluir o arquivo armazenado");
        }
    }

    public void delete(String publicId, String storagePath, String mimeType) {
        try {
            String resourceType = resourceTypeFromStoragePath(storagePath);
            if (resourceType == null) {
                resourceType = resourceTypeFor(resolveContentType(null, mimeType, null));
            }
            cloudinary.uploader().destroy(publicId, ObjectUtils.asMap("resource_type", resourceType));
        } catch (IOException | RuntimeException ex) {
            throw new BusinessException(HttpStatus.BAD_GATEWAY, "Falha ao excluir o arquivo armazenado");
        }
    }

    private String resolveContentType(String providerMimeType, String storedMimeType, String fileName) {
        if (isSpecificMimeType(providerMimeType)) {
            return providerMimeType;
        }
        if (isSpecificMimeType(storedMimeType)) {
            return storedMimeType;
        }
        String detected = detectMimeType(fileName);
        return detected == null ? "application/octet-stream" : detected;
    }

    private boolean isSpecificMimeType(String mimeType) {
        return mimeType != null && !mimeType.isBlank()
            && !mimeType.split(";", 2)[0].trim().equalsIgnoreCase("application/octet-stream");
    }

    private String detectMimeType(String fileName) {
        if (fileName == null || fileName.isBlank()) {
            return null;
        }
        String detected = URLConnection.guessContentTypeFromName(fileName);
        if (detected != null) {
            return detected;
        }
        String lowerName = fileName.toLowerCase(Locale.ROOT);
        if (lowerName.endsWith(".webp")) return "image/webp";
        if (lowerName.endsWith(".svg")) return "image/svg+xml";
        if (lowerName.endsWith(".mp4")) return "video/mp4";
        if (lowerName.endsWith(".mp3")) return "audio/mpeg";
        if (lowerName.endsWith(".wav")) return "audio/wav";
        return null;
    }

    private String resourceTypeFor(String mimeType) {
        if (mimeType.startsWith("image/")) return "image";
        if (mimeType.startsWith("audio/") || mimeType.startsWith("video/")) return "video";
        return "raw";
    }

    private String resourceTypeFromStoragePath(String storagePath) {
        if (storagePath == null) return null;
        String path = storagePath.toLowerCase(Locale.ROOT);
        if (path.contains("/image/")) return "image";
        if (path.contains("/video/")) return "video";
        if (path.contains("/raw/")) return "raw";
        return null;
    }

    public record UploadResult(String url, String publicId) {
    }
}
