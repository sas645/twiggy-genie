package com.twiggy.genie;

import com.google.genai.Client;
import com.sun.net.httpserver.HttpServer;
import java.io.IOException;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Deque;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.stream.Collectors;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

/** Speaks Google's web format on this computer and gives the answers a test has prepared, so tests need no key and no quota. */
class PretendGemini {

    private static final JsonMapper JSON = JsonMapper.builder().build();

    private final Deque<List<Object>> answers = new ArrayDeque<>();
    final List<JsonNode> requests = new ArrayList<>();
    final List<String> models = new ArrayList<>();
    private volatile Runnable meanwhile;

    static PretendGemini start() {
        try {
            PretendGemini gemini = new PretendGemini();
            HttpServer server = HttpServer.create(new InetSocketAddress("localhost", 0), 0);
            server.createContext("/", exchange -> {
                gemini.requests.add(JSON.readTree(exchange.getRequestBody().readAllBytes()));
                gemini.models.add(exchange.getRequestURI().getPath().replaceAll(".*/models/|:.*", ""));
                if (gemini.meanwhile != null) {
                    gemini.meanwhile.run();
                    gemini.meanwhile = null;
                }
                List<Object> prepared = gemini.answers.poll();
                List<Object> parts = prepared == null || prepared.isEmpty() ? null : prepared;
                byte[] body = (parts == null ? "{\"error\":{\"code\":429,\"message\":\"Quota exceeded\",\"status\":\"RESOURCE_EXHAUSTED\"}}"
                        : stream(parts)).getBytes(StandardCharsets.UTF_8);
                exchange.getResponseHeaders().set("Content-Type", parts == null ? "application/json" : "text/event-stream");
                exchange.sendResponseHeaders(parts == null ? 429 : 200, body.length);
                exchange.getResponseBody().write(body);
                exchange.close();
            });
            server.start();
            Client.setDefaultBaseUrls(Optional.of("http://localhost:" + server.getAddress().getPort()), Optional.empty());
            return gemini;
        } catch (IOException problem) {
            throw new IllegalStateException(problem);
        }
    }

    void clear() {
        answers.clear();
        requests.clear();
        models.clear();
        meanwhile = null;
    }

    /** Something that happens while the AI is still thinking. */
    PretendGemini meanwhile(Runnable event) {
        meanwhile = event;
        return this;
    }

    PretendGemini thenCalls(String tool, Map<String, Object> args) {
        answers.add(List.of(Map.of("text", "I should use a tool.", "thought", true),
                Map.of("functionCall", Map.of("name", tool, "args", args), "thoughtSignature", "c2ln")));
        return this;
    }

    PretendGemini thenSays(String... words) {
        answers.add(Arrays.stream(words).<Object>map(word -> Map.of("text", word)).toList());
        return this;
    }

    PretendGemini thenIsOutOfQuota() {
        answers.add(List.of());
        return this;
    }

    private static String stream(List<Object> parts) {
        return parts.stream().map(part -> "data: " + JSON.writeValueAsString(Map.of(
                        "candidates", List.of(Map.of("index", 0, "finishReason", "STOP",
                                "content", Map.of("role", "model", "parts", List.of(part)))),
                        "usageMetadata", Map.of("promptTokenCount", 900, "candidatesTokenCount", 20, "totalTokenCount", 920))))
                .collect(Collectors.joining("\r\n\r\n", "", "\r\n\r\n"));
    }
}
