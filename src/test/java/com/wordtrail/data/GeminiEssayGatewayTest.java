package com.wordtrail.data;

import com.sun.net.httpserver.HttpServer;
import com.wordtrail.entity.EssayReview;
import com.wordtrail.entity.EssayRevisionContext;
import com.wordtrail.usecase.AppException;
import java.net.InetSocketAddress;
import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.concurrent.atomic.AtomicReference;
import org.json.JSONArray;
import org.json.JSONObject;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import static org.junit.jupiter.api.Assertions.*;

class GeminiEssayGatewayTest {
    private static final String COURSE_ACCESS = "course-only-test-code-0123456789abcd";
    HttpServer server;
    URI endpoint;
    int status = 200;
    String response;
    final AtomicReference<String> header = new AtomicReference<>();
    final AtomicReference<JSONObject> submitted = new AtomicReference<>();

    @BeforeEach void open() throws Exception {
        server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        server.createContext("/review", exchange -> {
            try {
                header.set(exchange.getRequestHeaders().getFirst("x-goog-api-key"));
                submitted.set(new JSONObject(new String(exchange.getRequestBody().readAllBytes(), StandardCharsets.UTF_8)));
                byte[] bytes = response.getBytes(StandardCharsets.UTF_8);
                exchange.sendResponseHeaders(status, bytes.length);
                exchange.getResponseBody().write(bytes);
            } finally { exchange.close(); }
        });
        server.start();
        endpoint = URI.create("http://127.0.0.1:" + server.getAddress().getPort() + "/review");
    }

    @AfterEach void close() { server.stop(0); }

    private String envelope(JSONObject result) {
        JSONObject part = new JSONObject().put("text", result.toString());
        JSONObject candidate = new JSONObject().put("finishReason", "STOP")
                .put("content", new JSONObject().put("parts", new JSONArray().put(part)));
        return new JSONObject().put("candidates", new JSONArray().put(candidate)).toString();
    }

    private JSONObject result() {
        JSONObject scores = new JSONObject().put("spelling", 21).put("grammar", 20).put("clarity", 23).put("organization", 21);
        JSONObject typo = new JSONObject().put("kind", "Spelling").put("original", "recieve")
                .put("revision", "receive").put("reason", "Place e before i after c in this word.");
        return new JSONObject().put("scores", scores).put("corrections", new JSONArray().put(typo))
                .put("suggestions", new JSONArray().put("Explain what the letter contained."));
    }

    @Test void comparesAdjacentDraftsAndRechecksTheOriginalTopicInBothDeliveryModes() {
        String topic = "Should the library stay open later?";
        String revised = "I receive a letter.";
        EssayRevisionContext previous = new EssayRevisionContext("I recieve a letter.", "Check the spelling of recieve.");
        JSONObject changes = new JSONObject().put("improved", new JSONArray().put("Corrected recieve to receive."))
                .put("remaining", new JSONArray().put("Explain how evening hours would help a reader."));
        JSONObject current = guidedResult().put("corrections", new JSONArray()).put("comparison", changes);
        response = envelope(current);
        GeminiEssayGateway direct = new GeminiEssayGateway(endpoint, () -> "fixture");
        EssayReview review = direct.analyze(revised, topic, 12, previous, null);
        assertEquals(0, review.topicFeedback.score, "Fixing spelling cannot substitute for relevance.");
        assertEquals(java.util.List.of("Corrected recieve to receive."), review.comparison.improved);
        assertEquals(java.util.List.of("Explain how evening hours would help a reader."), review.comparison.remaining);
        JSONObject payload = submitted.get();
        JSONObject user = new JSONObject(payload.getJSONArray("contents").getJSONObject(0)
                .getJSONArray("parts").getJSONObject(0).getString("text"));
        assertEquals(topic, user.getString("topic"));
        assertEquals(revised, user.getString("draft"));
        JSONObject baseline = user.getJSONObject("previous");
        assertEquals(java.util.Set.of("draft", "feedback"), baseline.keySet());
        assertEquals(previous.draft, baseline.getString("draft"));
        assertEquals(previous.feedback, baseline.getString("feedback"));
        JSONObject schema = payload.getJSONObject("generationConfig").getJSONObject("responseJsonSchema");
        assertTrue(schema.getJSONArray("required").toList().contains("comparison"));
        assertTrue(schema.getJSONObject("properties").has("topicFeedback"));
        assertEquals(3, schema.getJSONObject("properties").getJSONObject("comparison").getJSONObject("properties")
                .getJSONObject("remaining").getInt("maxItems"));
        GeminiEssayGateway shared = new GeminiEssayGateway(endpoint, () -> { throw new AssertionError(); },
                () -> new HostedEssayReview(endpoint, COURSE_ACCESS));
        response = new JSONObject().put("status", 200).put("result", new JSONObject(envelope(current))).toString();
        assertEquals(review.comparison.improved, shared.analyze(revised, topic, 12, previous, null).comparison.improved);
        assertEquals(revised, submitted.get().getString("essay"));
        assertEquals(topic, submitted.get().getString("topic"));
        assertTrue(baseline.similar(submitted.get().getJSONObject("previous")));
        assertNull(header.get());
    }

    @Test void freeRevisionsPermitEmptyFindingsAndRejectUnexpectedOrUnusableComparisons() {
        GeminiEssayGateway gateway = new GeminiEssayGateway(endpoint, () -> "fixture");
        EssayRevisionContext previous = new EssayRevisionContext("A green tree.", "Try a complete sentence.");
        JSONObject comparison = new JSONObject().put("improved", new JSONArray()).put("remaining", new JSONArray());
        JSONObject revised = result().put("corrections", new JSONArray()).put("comparison", comparison);
        response = envelope(revised);
        EssayReview review = gateway.analyze("A green tree!", null, 4, previous, null);
        assertTrue(review.comparison.improved.isEmpty());
        assertTrue(review.comparison.remaining.isEmpty());
        assertNull(review.topicFeedback);
        JSONObject user = new JSONObject(submitted.get().getJSONArray("contents").getJSONObject(0)
                .getJSONArray("parts").getJSONObject(0).getString("text"));
        assertFalse(user.has("topic"));
        assertFalse(submitted.get().getJSONObject("generationConfig").getJSONObject("responseJsonSchema")
                .getJSONObject("properties").has("topicFeedback"));
        assertThrows(AppException.class, () -> gateway.analyze("First draft", null, 4, null));
        response = envelope(result());
        assertThrows(AppException.class, () -> gateway.analyze("Revised draft", null, 4, previous, null));
        assertNull(gateway.analyze("First draft", null, 4, null).comparison);
        assertFalse(submitted.get().getJSONObject("generationConfig").getJSONObject("responseJsonSchema")
                .getJSONObject("properties").has("comparison"));
        for (JSONArray invalid : java.util.List.of(new JSONArray().put(" "), new JSONArray().put(10),
                new JSONArray(java.util.List.of("one", "two", "three", "four")))) {
            comparison.put("remaining", invalid);
            response = envelope(revised);
            assertThrows(AppException.class, () -> gateway.analyze("Revised draft", null, 4, previous, null));
        }
    }

    @Test void sendsOnlyDraftAndContractAndReadsGroundedCorrections() {
        response = envelope(result());
        GeminiEssayGateway gateway = new GeminiEssayGateway(endpoint, () -> "environment-fixture");
        EssayReview review = gateway.analyze("I recieve a letter.", "session-fixture".toCharArray());
        assertEquals("session-fixture", header.get());
        assertEquals(85, review.total());
        assertEquals("receive", review.corrections.get(0).revision);
        assertEquals("I recieve a letter.", submitted.get().getJSONArray("contents").getJSONObject(0)
                .getJSONArray("parts").getJSONObject(0).getString("text"));
        assertEquals("application/json", submitted.get().getJSONObject("generationConfig").getString("responseMimeType"));
        assertTrue(submitted.get().getJSONObject("generationConfig").getJSONObject("responseJsonSchema").has("required"));
        assertFalse(submitted.get().toString().contains("session-fixture"));
        gateway.analyze("I recieve a letter.", new char[0]);
        assertEquals("environment-fixture", header.get());
    }

    @Test void sharedServiceReceivesTheDraftTopicAndLevelAndNeverReadsADeveloperKey() {
        GeminiEssayGateway gateway = new GeminiEssayGateway(endpoint,
                () -> { throw new AssertionError("Managed reviews must not read a key."); }, () -> new HostedEssayReview(endpoint, COURSE_ACCESS));
        response = new JSONObject().put("status", 200).put("result", new JSONObject(envelope(guidedResult()))).toString();
        String topic = "What should libraries change?";
        String draft = "I recieve a letter.";
        assertEquals(70, gateway.analyze(draft, topic, 14, null).total());
        assertEquals(java.util.Set.of("topic", "essay", "access", "level"), submitted.get().keySet());
        assertEquals(14, submitted.get().getInt("level"));
        assertEquals(topic, submitted.get().getString("topic"));
        assertEquals(draft, submitted.get().getString("essay"));
        assertEquals(COURSE_ACCESS, submitted.get().getString("access"));
        assertNull(header.get());

        response = new JSONObject().put("status", 200).put("result", new JSONObject(envelope(result()))).toString();
        assertEquals(85, gateway.analyze(draft, null, null).total());
        assertEquals(1, submitted.get().getInt("level"));
        assertEquals("", submitted.get().getString("topic"));
        response = "{\"status\":429}";
        assertTrue(assertThrows(AppException.class, () -> gateway.analyze(draft, null)).getMessage().contains("quota"));
        response = "{\"status\":403}";
        assertTrue(assertThrows(AppException.class, () -> gateway.analyze(draft, null)).getMessage().contains("Course access"));
        response = "<html>Sign in</html>";
        assertThrows(AppException.class, () -> gateway.analyze(draft, null));
        status = 503;
        assertThrows(AppException.class, () -> gateway.analyze(draft, null));
    }

    @Test void calibratesEachBandAndAllowsAReviewWithNoChanges() {
        JSONObject clean = result().put("suggestions", new JSONArray()).put("corrections", new JSONArray());
        response = envelope(clean);
        GeminiEssayGateway gateway = new GeminiEssayGateway(endpoint, () -> "fixture");
        for (int[] band : new int[][]{{1, 3, 2}, {5, 3, 2}, {6, 5, 3}, {10, 5, 3}, {11, 8, 4}, {15, 8, 4}}) {
            EssayReview review = gateway.analyze("Our garden gives us summer shade.", null, band[0], null);
            assertTrue(review.annotations.isEmpty());
            assertTrue(review.corrections.isEmpty());
            JSONObject schema = submitted.get().getJSONObject("generationConfig").getJSONObject("responseJsonSchema");
            JSONObject fields = schema.getJSONObject("properties");
            assertEquals(band[1], fields.getJSONObject("corrections").getInt("maxItems"));
            assertEquals(band[2], fields.getJSONObject("suggestions").getInt("maxItems"));
            assertFalse(fields.getJSONObject("suggestions").has("minItems"));
            String instructions = submitted.get().getJSONObject("systemInstruction").getJSONArray("parts")
                    .getJSONObject(0).getString("text");
            assertTrue(instructions.contains("Study level " + band[0] + " of 15."));
        }
        assertThrows(AppException.class, () -> gateway.analyze("Draft", null, 0, null));
        assertThrows(AppException.class, () -> gateway.analyze("Draft", null, 16, null));
    }

    @Test void readsExactPassagesAndPrioritiesAndKeepsLegacyAdviceUnanchored() {
        GeminiEssayGateway gateway = new GeminiEssayGateway(endpoint, () -> "fixture");
        JSONObject note = new JSONObject().put("quote", "a letter").put("priority", "medium")
                .put("advice", "Tell us who sent the letter.");
        response = envelope(result().put("suggestions", new JSONArray().put(note).put("Finish the story.")));
        EssayReview review = gateway.analyze("I recieve a letter.", null, 8, null);
        assertEquals("a letter", review.annotations.get(0).quote);
        assertEquals("medium", review.annotations.get(0).priority);
        assertEquals(review.annotations.get(0).advice, review.suggestions.get(0));
        assertEquals("", review.annotations.get(1).quote);
        note.put("priority", "purple");
        response = envelope(result().put("suggestions", new JSONArray().put(note)));
        assertThrows(AppException.class, () -> gateway.analyze("I recieve a letter.", null, 8, null));
    }

    @Test void aConfiguredSharedServiceNeverRepostsTheEssayToARedirectDestination() {
        server.createContext("/redirect", exchange -> {
            exchange.getRequestBody().close();
            exchange.getResponseHeaders().set("Location", endpoint.toString());
            exchange.sendResponseHeaders(302, -1);
            exchange.close();
        });
        GeminiEssayGateway gateway = new GeminiEssayGateway(endpoint, () -> "fixture", () -> new HostedEssayReview(endpoint.resolve("/redirect"), COURSE_ACCESS));
        assertThrows(AppException.class, () -> gateway.analyze("I wrote this.", null));
        assertNull(submitted.get());
    }

    @Test void courseConfigurationRequiresBothValuesInOnePrivateFile(@org.junit.jupiter.api.io.TempDir java.nio.file.Path directory)
            throws Exception {
        java.nio.file.Path settings = directory.resolve("wordtrail-essay.properties");
        String endpointSetting = "endpoint=https://script.google.com/macros/s/test-deployment/exec\n";
        assertThrows(AppException.class, () -> HostedEssayReview.fromFile(settings));
        java.nio.file.Files.writeString(settings, endpointSetting);
        assertThrows(AppException.class, () -> HostedEssayReview.fromFile(settings));
        java.nio.file.Files.writeString(settings, "access=" + COURSE_ACCESS);
        assertThrows(AppException.class, () -> HostedEssayReview.fromFile(settings));
        java.nio.file.Files.writeString(settings, endpointSetting + "access=" + COURSE_ACCESS);
        assertNotNull(HostedEssayReview.fromFile(settings));
    }

    @Test void invitationCanTravelWithAnExtractedAppOrSourceCheckout(@TempDir Path directory)
            throws Exception {
        Path desktop = Files.createDirectories(directory.resolve("app")).resolve("wordtrail.jar");
        Path target = Files.createDirectories(directory.resolve("target"));
        Path jar = target.resolve("wordtrail.jar");
        Path classes = target.resolve("classes");
        String settings = "endpoint=https://script.google.com/macros/s/test-deployment/exec\naccess=" + COURSE_ACCESS;
        Files.writeString(directory.resolve("wordtrail-essay.properties"), settings);
        // A standalone JAR must not silently load an unrelated parent folder's invitation.
        assertNull(HostedEssayReview.fromInstallation(desktop));
        assertNull(HostedEssayReview.fromInstallation(jar));
        Files.createFile(directory.resolve("WordTrail.exe"));
        assertNotNull(HostedEssayReview.fromInstallation(desktop));
        Files.createFile(directory.resolve("pom.xml"));
        assertNotNull(HostedEssayReview.fromInstallation(jar));
        assertNotNull(HostedEssayReview.fromInstallation(classes));
        Path besideJar = desktop.resolveSibling("wordtrail-essay.properties");
        Files.writeString(besideJar, "invalid");
        assertThrows(AppException.class, () -> HostedEssayReview.fromInstallation(desktop));
        Files.writeString(besideJar, settings);
        Files.delete(directory.resolve("wordtrail-essay.properties"));
        assertNotNull(HostedEssayReview.fromInstallation(desktop));
        assertNull(HostedEssayReview.fromInstallation(jar));
    }

    @Test void onlyGoogleDeploymentAndOneTimeResultAddressesAreAccepted() {
        String url = "https://script.google.com/macros/s/example_ID-1/exec";
        assertEquals(URI.create(url), HostedEssayReview.deployment(url));
        assertNull(HostedEssayReview.deployment(" "));
        for (String invalid : java.util.List.of(url + "?x=1", url + "#fragment", url.replace("/exec", "/dev"),
                url.replace("https:", "http:"), url.replace("google.com", "google.com.example.org"),
                url.replace("script.google.com", "me@script.google.com"))) {
            assertThrows(AppException.class, () -> HostedEssayReview.deployment(invalid));
        }
        String echo = "https://script.googleusercontent.com/macros/echo?user_content_key=test";
        java.net.http.HttpRequest get = HostedEssayReview.resultRequest(echo);
        assertEquals(URI.create(echo), get.uri());
        assertEquals("GET", get.method());
        assertFalse(get.bodyPublisher().isPresent());
        assertTrue(get.headers().firstValue("x-goog-api-key").isEmpty());
        for (String invalid : java.util.List.of("", url, "https://accounts.google.com/",
                echo.replace("https:", "http:"), echo.replace("/echo", "/other"),
                echo.replace("script.googleusercontent.com", "script.googleusercontent.com.example.org"))) {
            assertThrows(AppException.class, () -> HostedEssayReview.resultRequest(invalid));
        }
    }


    private JSONObject guidedResult() {
        JSONObject feedback = result();
        feedback.put("scores", new JSONObject().put("spelling", 17).put("grammar", 18)
                .put("clarity", 19).put("organization", 16));
        return feedback.put("topicFeedback", new JSONObject().put("score", 0)
                .put("assessment", "The letter never addresses library hours.")
                .put("advice", "Explain how a reader with an evening shift would use the library."));
    }

    @Test void sendsTheExactTopicAndGradesRelevanceIndependentlyOfLanguage() {
        String topic = "Should the library stay open later?";
        String draft = "I recieve a letter.";
        response = envelope(guidedResult());
        GeminiEssayGateway gateway = new GeminiEssayGateway(endpoint, () -> "fixture");
        EssayReview review = gateway.analyze(draft, topic, null);
        assertEquals(70, review.total());
        assertEquals(0, review.topicFeedback.score);
        assertEquals(topic, review.topicFeedback.topic);
        assertTrue(review.topicFeedback.advice.contains("evening shift"));
        JSONObject payload = submitted.get();
        String prompt = payload.getJSONArray("contents").getJSONObject(0).getJSONArray("parts")
                .getJSONObject(0).getString("text");
        assertEquals(topic, new JSONObject(prompt).getString("topic"));
        assertEquals(draft, new JSONObject(prompt).getString("draft"));
        JSONObject schema = payload.getJSONObject("generationConfig").getJSONObject("responseJsonSchema");
        JSONObject fields = schema.getJSONObject("properties");
        assertTrue(schema.getJSONArray("required").toList().contains("topicFeedback"));
        assertTrue(fields.getJSONObject("topicFeedback").getJSONArray("required").toList().contains("advice"));
        assertEquals(20, fields.getJSONObject("scores").getJSONObject("properties")
                .getJSONObject("grammar").getInt("maximum"));
        response = envelope(result());
        assertEquals(85, gateway.analyze(draft, null, null).total());
        JSONObject freeFields = submitted.get().getJSONObject("generationConfig").getJSONObject("responseJsonSchema")
                .getJSONObject("properties");
        assertFalse(freeFields.has("topicFeedback"));
        assertEquals(25, freeFields.getJSONObject("scores").getJSONObject("properties")
                .getJSONObject("grammar").getInt("maximum"));
    }

    @Test void rejectsMissingRelevanceInvalidGuidedScoresAndSpuriousFreeWritingGrades() {
        String topic = "Should libraries stay open later?";
        GeminiEssayGateway gateway = new GeminiEssayGateway(endpoint, () -> "fixture");
        response = envelope(result());
        assertThrows(AppException.class, () -> gateway.analyze("Draft", topic, null));
        JSONObject missingAdvice = guidedResult();
        missingAdvice.getJSONObject("topicFeedback").remove("advice");
        response = envelope(missingAdvice);
        assertThrows(AppException.class, () -> gateway.analyze("Draft", topic, null));
        JSONObject over = guidedResult();
        over.getJSONObject("topicFeedback").put("score", 21);
        response = envelope(over);
        assertThrows(AppException.class, () -> gateway.analyze("Draft", topic, null));
        JSONObject fraction = guidedResult();
        fraction.getJSONObject("topicFeedback").put("score", 13.5);
        response = envelope(fraction);
        assertThrows(AppException.class, () -> gateway.analyze("Draft", topic, null));
        response = envelope(guidedResult());
        assertThrows(AppException.class, () -> gateway.analyze("Draft", null, null));
    }

    @Test void missingKeysQuotaBlockAndMalformedResponsesLeaveNoScore() {
        response = "{}";
        GeminiEssayGateway gateway = new GeminiEssayGateway(endpoint, () -> null);
        assertThrows(AppException.class, () -> gateway.analyze("Draft", null));
        assertNull(submitted.get());
        char[] key = "fake".toCharArray();
        status = 429;
        assertTrue(assertThrows(AppException.class, () -> gateway.analyze("Draft", key)).getMessage().contains("quota"));
        status = 403;
        assertTrue(assertThrows(AppException.class, () -> gateway.analyze("Draft", key)).getMessage().contains("key"));
        status = 503;
        assertThrows(AppException.class, () -> gateway.analyze("Draft", key));
        status = 200;
        response = "{\"candidates\":[{\"finishReason\":\"SAFETY\"}]}";
        assertThrows(AppException.class, () -> gateway.analyze("Draft", key));
        response = "{}";
        assertThrows(AppException.class, () -> gateway.analyze("Draft", key));
        JSONObject invalid = result();
        invalid.getJSONObject("scores").put("grammar", 18.5);
        response = envelope(invalid);
        assertThrows(AppException.class, () -> gateway.analyze("Draft", key));
    }

    @Test void publicDownloadNeedsAffirmativeConsentAndSendsNoCredential() {
        GeminiEssayGateway gateway = new GeminiEssayGateway(endpoint, () -> null, () -> null, endpoint);
        String essay = "I recieve a letter.";
        assertThrows(AppException.class, () -> gateway.analyze(essay, null, 4, null, null, false));
        assertNull(submitted.get());
        GeminiEssayGateway shared = new GeminiEssayGateway(endpoint,
                () -> { throw new AssertionError("An explicitly shared review must not use a personal key."); },
                () -> { throw new AssertionError("An explicitly public review must not use a private invitation."); },
                endpoint);
        response = new JSONObject().put("status", 200).put("result", new JSONObject(envelope(result()))).toString();
        assertNotNull(shared.analyze(essay, null, 4, null, null, true));
        assertEquals(java.util.Set.of("essay", "topic", "level", "audience", "eligible"), submitted.get().keySet());
        assertTrue(submitted.get().getBoolean("eligible"));
        assertEquals("adult-demo-v1", submitted.get().getString("audience"));
        assertNull(header.get());
        response = "{\"status\":429}";
        assertTrue(assertThrows(AppException.class,
                () -> shared.analyze(essay, null, 4, null, null, true)).getMessage().contains("quota"));
    }
}
