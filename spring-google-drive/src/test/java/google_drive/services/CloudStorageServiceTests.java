package google_drive.services;

import com.cloudinary.Cloudinary;
import com.cloudinary.Uploader;
import google_drive.config.CloudinaryProperties;
import google_drive.config.PreviewProperties;
import google_drive.dtos.res.PreviewResource;
import google_drive.exceptions.BusinessException;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.mock.web.MockMultipartFile;

import java.io.ByteArrayInputStream;
import java.time.Duration;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

class CloudStorageServiceTests {
    private final StorageHttpClient client = mock(StorageHttpClient.class);
    private final Cloudinary cloudinary = mock(Cloudinary.class);
    private final Uploader uploader = mock(Uploader.class);
    private final CloudStorageService service = new CloudStorageService(
        cloudinary,
        new CloudinaryProperties("cloud", "key", "secret", "folder"),
        new PreviewProperties(Duration.ofSeconds(1), Duration.ofSeconds(1), List.of("res.cloudinary.com"), 1, 2, 4, 1000),
        client
    );

    @Test
    void forwardsRangeAndPreservesProviderHeaders() {
        HttpHeaders headers = new HttpHeaders();
        headers.setContentType(org.springframework.http.MediaType.parseMediaType("video/mp4"));
        headers.setContentLength(100);
        headers.set(HttpHeaders.CONTENT_RANGE, "bytes 0-99/1000");
        when(client.fetch(any(), eq("bytes=0-99"))).thenReturn(response(206, headers));
        PreviewResource result = service.preview("https://res.cloudinary.com/cloud/raw/upload/file", "application/octet-stream", "video.mp4", "bytes=0-99");
        assertEquals(206, result.statusCode());
        assertEquals("video/mp4", result.contentType());
        assertEquals("100", result.contentLength());
        assertEquals("bytes 0-99/1000", result.contentRange());
        verify(client).fetch(any(), eq("bytes=0-99"));
    }

    @Test
    void usesStoredMimeWhenProviderOmitsContentType() {
        when(client.fetch(any(), isNull())).thenReturn(response(200, new HttpHeaders()));
        assertEquals("application/pdf", service.preview("https://res.cloudinary.com/cloud/raw/upload/file", "application/pdf", "file.pdf", null).contentType());
    }

    @Test
    void storedMimeWinsWhenCloudinaryReturnsOctetStream() {
        HttpHeaders headers = new HttpHeaders();
        headers.setContentType(org.springframework.http.MediaType.APPLICATION_OCTET_STREAM);
        when(client.fetch(any(), isNull())).thenReturn(response(200, headers));
        assertEquals("image/png", service.preview("https://res.cloudinary.com/cloud/raw/upload/file", "image/png", "file.bin", null).contentType());
    }

    @Test
    void detectsPngAndJpegByExtensionWhenStoredMimeIsMissing() {
        HttpHeaders headers = new HttpHeaders();
        headers.setContentType(org.springframework.http.MediaType.APPLICATION_OCTET_STREAM);
        when(client.fetch(any(), isNull())).thenReturn(response(200, headers));
        assertEquals("image/png", service.preview("https://res.cloudinary.com/cloud/raw/upload/file", null, "imagem.png", null).contentType());
        assertEquals("image/jpeg", service.preview("https://res.cloudinary.com/cloud/raw/upload/file", "application/octet-stream", "foto.jpeg", null).contentType());
    }

    @Test
    void selectsCloudinaryResourceTypeForNewUploads() throws Exception {
        when(cloudinary.uploader()).thenReturn(uploader);
        when(uploader.upload(any(byte[].class), anyMap())).thenReturn(java.util.Map.of("secure_url", "https://res.cloudinary.com/cloud/image/upload/file", "public_id", "folder/file"));
        service.upload(new MockMultipartFile("file", "foto.png", "image/png", new byte[]{1}));
        verify(uploader).upload(any(byte[].class), argThat(options -> "image".equals(options.get("resource_type"))));
    }

    @Test
    void fallsBackToOctetStream() {
        when(client.fetch(any(), isNull())).thenReturn(response(200, new HttpHeaders()));
        assertEquals("application/octet-stream", service.preview("https://res.cloudinary.com/cloud/raw/upload/file", null, "file", null).contentType());
    }

    @Test
    void rejectsInvalidRangeAndUntrustedUrls() {
        assertEquals(HttpStatus.REQUESTED_RANGE_NOT_SATISFIABLE, assertThrows(BusinessException.class,
            () -> service.preview("https://res.cloudinary.com/cloud/raw/upload/file", "text/plain", "file", "bytes=0-1,4-5")).getStatus());
        assertEquals(HttpStatus.BAD_GATEWAY, assertThrows(BusinessException.class,
            () -> service.preview("http://res.cloudinary.com/cloud/raw/upload/file", "text/plain", "file", null)).getStatus());
        assertEquals(HttpStatus.BAD_GATEWAY, assertThrows(BusinessException.class,
            () -> service.preview("https://localhost/file", "text/plain", "file", null)).getStatus());
        verifyNoInteractions(client);
    }

    @Test
    void mapsNotFoundAndRangeNotSatisfiable() {
        when(client.fetch(any(), isNull())).thenReturn(response(404, new HttpHeaders()));
        assertEquals(HttpStatus.NOT_FOUND, assertThrows(BusinessException.class,
            () -> service.preview("https://res.cloudinary.com/cloud/raw/upload/file", "text/plain", "file", null)).getStatus());
        HttpHeaders headers = new HttpHeaders();
        headers.set(HttpHeaders.CONTENT_RANGE, "bytes */1000");
        when(client.fetch(any(), eq("bytes=999-"))).thenReturn(response(416, headers));
        PreviewResource result = service.preview("https://res.cloudinary.com/cloud/raw/upload/file", "text/plain", "file", "bytes=999-");
        assertEquals(416, result.statusCode());
        assertEquals("bytes */1000", result.contentRange());
    }

    private StorageHttpClient.StorageResponse response(int status, HttpHeaders headers) {
        return new StorageHttpClient.StorageResponse(status, new ByteArrayInputStream(new byte[]{1, 2}), headers);
    }
}
