package google_drive.dtos.res;

import java.io.InputStream;

public record PreviewResource(
    int statusCode,
    InputStream inputStream,
    String contentType,
    String contentLength,
    String contentRange,
    String acceptRanges,
    String etag,
    String lastModified,
    String fileName
) {
}