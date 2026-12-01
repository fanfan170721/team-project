package com.wordtrail.data;

import com.sun.net.httpserver.HttpServer;
import com.wordtrail.entity.EssayReview;
import com.wordtrail.usecase.AppException;
import java.net.InetSocketAddress;
import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.util.concurrent.atomic.AtomicReference;
import org.json.JSONArray;
import org.json.JSONObject;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class GeminiEssayGatewayTest {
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
}
