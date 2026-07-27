package google_drive.controllers;

import google_drive.dtos.req.RenameFileRequest;
import google_drive.dtos.req.ShareFileRequest;
import google_drive.dtos.res.FileResponse;
import google_drive.dtos.res.PreviewResource;
import google_drive.security.AuthenticatedUser;
import google_drive.services.FileService;
import jakarta.validation.Valid;
import org.springframework.http.*;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.servlet.mvc.method.annotation.StreamingResponseBody;

import java.nio.charset.StandardCharsets;
import java.net.URLEncoder;
import java.io.IOException;
import java.io.InputStream;
import java.util.List;

@RestController
@RequestMapping("/api/arquivos")
public class FileController {
    private final FileService fileService;

    public FileController(FileService fileService) {
        this.fileService = fileService;
    }

    @PostMapping(value = "/upload", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public ResponseEntity<FileResponse> upload(@RequestParam("file") MultipartFile file, @RequestParam(required = false) String pastaId, @AuthenticationPrincipal AuthenticatedUser user) {
        return ResponseEntity.status(HttpStatus.CREATED).body(fileService.upload(file, pastaId, user.id()));
    }

    @GetMapping
    public ResponseEntity<List<FileResponse>> list(@RequestParam(required = false) String pastaId, @AuthenticationPrincipal AuthenticatedUser user) {
        return ResponseEntity.ok(fileService.listOwned(pastaId, user.id()));
    }

    @GetMapping("/compartilhados")
    public ResponseEntity<List<FileResponse>> listShared(@AuthenticationPrincipal AuthenticatedUser user) {
        return ResponseEntity.ok(fileService.listShared(user.id()));
    }

    @GetMapping("/{id}/download")
    public ResponseEntity<byte[]> download(@PathVariable String id, @AuthenticationPrincipal AuthenticatedUser user) {
        FileService.DownloadedFile file = fileService.download(id, user.id());
        HttpHeaders headers = new HttpHeaders();
        headers.setContentType(MediaType.parseMediaType(file.mimeType()));
        headers.setContentDisposition(ContentDisposition.attachment().filename(file.name(), StandardCharsets.UTF_8).build());
        return new ResponseEntity<>(file.content(), headers, HttpStatus.OK);
    }

    @GetMapping("/{id}/preview")
    public ResponseEntity<StreamingResponseBody> preview(
        @PathVariable String id,
        @RequestHeader(value = "Range", required = false) String range,
        @AuthenticationPrincipal AuthenticatedUser user
    ) {
        PreviewResource file = fileService.preview(id, user.id(), range);
        HttpHeaders headers = new HttpHeaders();
        headers.set(HttpHeaders.CONTENT_TYPE, file.contentType());
        headers.set(HttpHeaders.CONTENT_DISPOSITION, contentDisposition(file.fileName()));
        headers.set(HttpHeaders.ACCEPT_RANGES, valueOrDefault(file.acceptRanges(), "bytes"));
        headers.set("X-Content-Type-Options", "nosniff");
        headers.set(HttpHeaders.CACHE_CONTROL, "private, max-age=300, must-revalidate");
        copyHeader(headers, HttpHeaders.CONTENT_LENGTH, file.contentLength());
        copyHeader(headers, HttpHeaders.CONTENT_RANGE, file.contentRange());
        copyHeader(headers, HttpHeaders.ETAG, file.etag());
        copyHeader(headers, HttpHeaders.LAST_MODIFIED, file.lastModified());
        if (file.statusCode() == HttpStatus.REQUESTED_RANGE_NOT_SATISFIABLE.value()) {
            close(file.inputStream());
            return ResponseEntity.status(HttpStatus.REQUESTED_RANGE_NOT_SATISFIABLE).headers(headers).build();
        }
        StreamingResponseBody body = output -> copy(file.inputStream(), output);
        return ResponseEntity.status(file.statusCode()).headers(headers).body(body);
    }

    private void copy(InputStream input, java.io.OutputStream output) throws IOException {
        try (input) {
            byte[] buffer = new byte[8192];
            int read;
            while ((read = input.read(buffer)) != -1) {
                output.write(buffer, 0, read);
            }
        }
    }

    private void close(InputStream input) {
        try {
            input.close();
        } catch (IOException ignored) {
        }
    }

    private void copyHeader(HttpHeaders headers, String name, String value) {
        if (value != null && !value.isBlank()) {
            headers.set(name, value);
        }
    }

    private String valueOrDefault(String value, String fallback) {
        return value == null || value.isBlank() ? fallback : value;
    }

    private String contentDisposition(String fileName) {
        String safeName = fileName == null ? "arquivo" : fileName
            .replaceAll("[\\r\\n\\\"\\\\/]", "_")
            .trim();
        if (safeName.isBlank()) {
            safeName = "arquivo";
        }
        String fallback = safeName.replaceAll("[^\\x20-\\x7E]", "_");
        String encoded = URLEncoder.encode(safeName, StandardCharsets.UTF_8).replace("+", "%20");
        return "inline; filename=\"" + fallback + "\"; filename*=UTF-8''" + encoded;
    }

    @PutMapping("/{id}")
    public ResponseEntity<FileResponse> rename(@PathVariable String id, @Valid @RequestBody RenameFileRequest request, @AuthenticationPrincipal AuthenticatedUser user) {
        return ResponseEntity.ok(fileService.rename(id, request.name(), user.id()));
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<Void> delete(@PathVariable String id, @AuthenticationPrincipal AuthenticatedUser user) {
        fileService.delete(id, user.id());
        return ResponseEntity.noContent().build();
    }

    @PostMapping("/{id}/compartilhar")
    public ResponseEntity<Void> share(@PathVariable String id, @Valid @RequestBody ShareFileRequest request, @AuthenticationPrincipal AuthenticatedUser user) {
        fileService.share(id, request, user.id());
        return ResponseEntity.noContent().build();
    }
}
