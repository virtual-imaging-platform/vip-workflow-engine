package fr.insalyon.creatis.moteurlite.util;

import java.net.URI;
import java.net.URISyntaxException;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.net.http.HttpResponse.BodyHandlers;
import java.time.Duration;
import java.util.Optional;

import org.springframework.http.ContentDisposition;

import fr.insalyon.creatis.moteurlite.MoteurLiteException;

public class DownloadUtils {

    public static Optional<String> resolveRemoteFilename(URI downloadUrl, int maxContentDispositionLength)
            throws MoteurLiteException {
        URI uri = downloadUrl;

        HttpClient client = HttpClient.newBuilder()
                .followRedirects(HttpClient.Redirect.NORMAL)
                .connectTimeout(Duration.ofSeconds(10))
                .build();

        HttpRequest request = HttpRequest.newBuilder(uri)
                .GET()
                .build();
        try {
            HttpResponse<Void> response = client.send(request, BodyHandlers.discarding());
            Optional<String> contentDispositionStr = response.headers()
                    .firstValue("Content-Disposition")
                    .filter(value -> value.length() <= maxContentDispositionLength);
            if (contentDispositionStr.isPresent()) {
                return Optional.ofNullable(getFilename(contentDispositionStr.get()));
            } else {
                return contentDispositionStr;
            }
        } catch (java.io.IOException | InterruptedException e) {
            throw new MoteurLiteException("Http error while resolving filename for URI " + downloadUrl.toString(), e);
        }
    }

    public static Optional<URI> getURI(String inputValue, boolean throwOnError) throws MoteurLiteException {
        try {
            return Optional.of(new URI(inputValue));
        } catch (URISyntaxException e) {
            if (throwOnError) {
                throw new MoteurLiteException("Error parsing URI : " + inputValue, e);
            }
            return Optional.empty();
        }
    }

    public static ContentDisposition parseWithFallback(String header) {
        try {
            return ContentDisposition.parse(header);
        } catch (IllegalArgumentException ex) {
            // filename* might be invalid; try removing it (everything until a semicolon)
            if (header.matches("(?is).*;\\s*filename\\*\\s*=.*")) {
                String withoutExtended = header.replaceAll("(?i);\\s*filename\\*\\s*=\\s*[^;]*", "");
                return ContentDisposition.parse(withoutExtended);
            }
            throw ex;
        }
    }

    public static String getFilename(String header) {
        if (header == null || header.isBlank()) {
            return null;
        }
        return parseWithFallback(header).getFilename();
    }

}
