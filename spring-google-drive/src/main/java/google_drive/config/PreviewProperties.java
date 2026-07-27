package google_drive.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

import java.time.Duration;
import java.util.List;

@ConfigurationProperties(prefix = "app.preview")
public record PreviewProperties(
    Duration connectTimeout,
    Duration requestTimeout,
    List<String> allowedStorageHosts,
    int executorCorePoolSize,
    int executorMaxPoolSize,
    int executorQueueCapacity,
    long asyncTimeout
) {
    public PreviewProperties {
        connectTimeout = connectTimeout == null ? Duration.ofSeconds(15) : connectTimeout;
        requestTimeout = requestTimeout == null ? Duration.ofMinutes(5) : requestTimeout;
        allowedStorageHosts = allowedStorageHosts == null || allowedStorageHosts.isEmpty()
            ? List.of("res.cloudinary.com") : List.copyOf(allowedStorageHosts);
        executorCorePoolSize = executorCorePoolSize <= 0 ? 4 : executorCorePoolSize;
        executorMaxPoolSize = executorMaxPoolSize <= 0 ? 16 : executorMaxPoolSize;
        executorQueueCapacity = executorQueueCapacity <= 0 ? 100 : executorQueueCapacity;
        asyncTimeout = asyncTimeout <= 0 ? 300_000L : asyncTimeout;
    }
}
