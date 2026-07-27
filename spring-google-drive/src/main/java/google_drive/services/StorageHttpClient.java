package google_drive.services;

import org.springframework.http.HttpHeaders;

import java.io.InputStream;
import java.net.URI;

public interface StorageHttpClient {
    StorageResponse fetch(URI uri, String range);

    record StorageResponse(int statusCode, InputStream body, HttpHeaders headers) {
    }
}
