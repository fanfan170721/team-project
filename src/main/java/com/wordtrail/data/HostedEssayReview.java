package com.wordtrail.data;

import com.wordtrail.entity.EssayRevisionContext;
import com.wordtrail.usecase.AppException;
import java.io.IOException;
import java.io.InputStream;
import java.net.URI;
import java.net.URISyntaxException;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.InvalidPathException;
import java.nio.file.Path;
import java.time.Duration;
import java.util.Properties;
import org.json.JSONException;
import org.json.JSONObject;

/** Sends the draft and assignment to the private course deployment using its paired access code. */
final class HostedEssayReview {
    private final URI endpoint;
    private final String access;

    HostedEssayReview(URI endpoint, String access) {
        this.endpoint = endpoint;
        this.access = access;
    }

    static HostedEssayReview configured() {
        String location = System.getProperty("wordtrail.essayConfig");
        if (location == null || location.isBlank()) { location = System.getenv("WORDTRAIL_ESSAY_CONFIG"); }
        try {
            if (location != null && !location.isBlank()) { return fromFile(Path.of(location)); }
            Path code = Path.of(HostedEssayReview.class.getProtectionDomain().getCodeSource().getLocation().toURI());
            Path sidecar = code.resolveSibling("wordtrail-essay.properties");
            return Files.notExists(sidecar) ? null : fromFile(sidecar);
        } catch (InvalidPathException | URISyntaxException ex) {
            throw configurationError();
        }
    }

    static HostedEssayReview fromFile(Path path) {
        Properties settings = new Properties();
        try (InputStream input = Files.newInputStream(path)) {
            settings.load(input);
        } catch (IOException | IllegalArgumentException ex) {
            throw configurationError();
        }
        String access = settings.getProperty("access", "");
        URI endpoint = deployment(settings.getProperty("endpoint"));
        if (endpoint == null || !access.matches("[A-Za-z0-9_-]{32,128}")) { throw configurationError(); }
        return new HostedEssayReview(endpoint, access);
    }

    private static AppException configurationError() {
        return new AppException("WordTrail could not load the private course review configuration. Contact the project maintainer.");
    }

    static URI deployment(String value) {
        if (value == null || value.isBlank()) { return null; }
        try {
            URI uri = URI.create(value.strip());
            if (googleHost(uri, "script.google.com") && uri.getRawQuery() == null
                    && uri.getRawPath().matches("/macros/s/[A-Za-z0-9_-]+/exec")) {
                return uri;
            }
        } catch (IllegalArgumentException ignored) {
            // Never echo the configured URL or credentials into learner-facing status.
        }
        throw new AppException("The essay service address is invalid. Contact the project maintainer.");
    }

    private static boolean googleHost(URI uri, String name) {
        return "https".equalsIgnoreCase(uri.getScheme()) && name.equalsIgnoreCase(uri.getHost())
                && uri.getUserInfo() == null && uri.getRawFragment() == null && uri.getPort() == -1;
    }

    static HttpRequest resultRequest(String location) {
        try {
            URI uri = URI.create(location);
            if (googleHost(uri, "script.googleusercontent.com") && "/macros/echo".equals(uri.getRawPath())) {
                return HttpRequest.newBuilder(uri).timeout(Duration.ofSeconds(20)).GET().build();
            }
        } catch (IllegalArgumentException ignored) {
            // Sign-in redirects and unexpected destinations must never receive the draft.
        }
        throw new AppException("The shared review service did not return a public result. Your draft is still here.");
    }

    JSONObject submit(HttpClient client, String essay, String topic, int level, EssayRevisionContext previous)
            throws IOException, InterruptedException {
        JSONObject payload = new JSONObject().put("essay", essay).put("topic", topic == null ? "" : topic)
                .put("access", access).put("level", level);
        if (previous != null) { payload.put("previous", previousDraft(previous)); }
        HttpRequest request = HttpRequest.newBuilder(endpoint).timeout(Duration.ofSeconds(80))
                .header("Content-Type", "application/json; charset=UTF-8")
                .POST(HttpRequest.BodyPublishers.ofString(payload.toString(), StandardCharsets.UTF_8)).build();
        HttpResponse.BodyHandler<String> json = HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8);
        HttpResponse<String> response = client.send(request, json);
        if (response.statusCode() == 302 || response.statusCode() == 303) {
            // ContentService hands back a one-time result URL. Fetch it without resending the essay.
            HttpRequest result = resultRequest(response.headers().firstValue("Location").orElse(""));
            response = client.send(result, json);
        }
        if (response.statusCode() != 200) { throw serviceError(response.statusCode()); }
        try {
            JSONObject envelope = new JSONObject(response.body());
            int status = envelope.getInt("status");
            if (status != 200) { throw serviceError(status); }
            return envelope.getJSONObject("result");
        } catch (JSONException ex) {
            throw new AppException("The shared review service returned an unreadable result. Your draft is still here.");
        }
    }

    static JSONObject previousDraft(EssayRevisionContext previous) {
        return new JSONObject().put("draft", previous.draft).put("feedback", previous.feedback);
    }

    private static AppException serviceError(int status) {
        if (status == 401 || status == 403) {
            return new AppException("Course access was declined. Ask the project maintainer for the current course build. Your draft is still here.");
        }
        if (status == 429) {
            return new AppException("The shared review quota is exhausted. Keep your draft and try again later.");
        }
        return new AppException("The shared review service is unavailable (HTTP " + status + "). Your draft is still here.");
    }
}
