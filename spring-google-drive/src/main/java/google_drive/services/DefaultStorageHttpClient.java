package google_drive.services;

import google_drive.config.PreviewProperties;
import google_drive.exceptions.BusinessException;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;

import java.io.IOException;
import java.io.InputStream;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.util.Locale;

@Service
public class DefaultStorageHttpClient implements StorageHttpClient {
    private static final int MAX_REDIRECTS = 3;
    private final HttpClient client;
    private final PreviewProperties properties;

    public DefaultStorageHttpClient(PreviewProperties properties) {
        this.properties = properties;
        this.client = HttpClient.newBuilder()
            .connectTimeout(properties.connectTimeout())
            .followRedirects(HttpClient.Redirect.NEVER)
            .build();
    }

    @Override
    public StorageResponse fetch(URI initialUri, String range) {
        URI uri = initialUri;
        for (int redirects = 0; redirects <= MAX_REDIRECTS; redirects++) {
            validateCloudinaryUri(uri);
            HttpRequest.Builder request = HttpRequest.newBuilder(uri)
                .timeout(properties.requestTimeout())
                .GET();
            if (range != null) {
                request.header("Range", range);
            }
            try {
                HttpResponse<InputStream> response = client.send(request.build(), HttpResponse.BodyHandlers.ofInputStream());
                int status = response.statusCode();
                if (status / 100 == 3) {
                    close(response.body());
                    String location = response.headers().firstValue("Location")
                        .orElseThrow(() -> storageError(HttpStatus.BAD_GATEWAY));
                    uri = uri.resolve(location);
                    continue;
                }
                return new StorageResponse(status, response.body(), toSpringHeaders(response));
            } catch (InterruptedException ex) {
                Thread.currentThread().interrupt();
                throw storageError(HttpStatus.SERVICE_UNAVAILABLE);
            } catch (IOException | RuntimeException ex) {
                if (ex instanceof BusinessException businessException) {
                    throw businessException;
                }
                throw storageError(HttpStatus.BAD_GATEWAY);
            }
        }
        throw storageError(HttpStatus.BAD_GATEWAY);
    }

    private HttpHeaders toSpringHeaders(HttpResponse<InputStream> response) {
        HttpHeaders headers = new HttpHeaders();
        response.headers().map().forEach((name, values) -> headers.put(name, values));
        return headers;
    }

    private void validateCloudinaryUri(URI uri) {
        String host = uri.getHost();
        boolean validHost = host != null && properties.allowedStorageHosts().stream()
            .map(value -> value.toLowerCase(Locale.ROOT))
            .anyMatch(allowed -> host.equalsIgnoreCase(allowed) || host.toLowerCase(Locale.ROOT).endsWith("." + allowed));
        if (!"https".equalsIgnoreCase(uri.getScheme()) || !validHost || uri.getUserInfo() != null) {
            throw storageError(HttpStatus.BAD_GATEWAY);
        }
    }

    private void close(InputStream stream) {
        try {
            stream.close();
        } catch (IOException ignored) {
        }
    }

    private BusinessException storageError(HttpStatus status) {
        return new BusinessException(status, status == HttpStatus.SERVICE_UNAVAILABLE
            ? "Serviço de armazenamento temporariamente indisponível"
            : "Não foi possível carregar o arquivo armazenado");
    }
}
