package com.twiggy.genie;

import static org.assertj.core.api.Assertions.assertThat;

import com.twiggy.MovableClock;
import com.twiggy.TestUsers;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpRequest.BodyPublishers;
import java.net.http.HttpResponse;
import java.net.http.HttpResponse.BodyHandlers;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;
import org.junit.jupiter.api.BeforeEach;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.SpringBootTest.WebEnvironment;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.test.web.servlet.assertj.MockMvcTester;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

/** Whole chats against a running server. The AI is played by PretendGemini; tools, rules and database are the real ones. */
@SpringBootTest(webEnvironment = WebEnvironment.RANDOM_PORT, properties = "twiggy.gemini-models=one,two,three")
@AutoConfigureMockMvc
@Import(MovableClock.class)
abstract class PlayedChat {

    static final PretendGemini GEMINI = PretendGemini.start();
    static final JsonMapper JSON = JsonMapper.builder().build();
    static final String DOSA = "D0001";     // Mysore Masala Dosa, 343 rupees, in Bengaluru
    static final String CHICKEN = "D0002";
    static final String LEMON_RICE_WITH_PEANUT = "D0010";

    record Event(String name, JsonNode data) {}

    /** All events of one turn. */
    record Answer(List<Event> events) {
        String text() {
            return events.stream().filter(event -> event.name().equals("text")).map(event -> event.data().get("text").asString())
                    .collect(Collectors.joining());
        }

        List<String> names() { return events.stream().map(Event::name).filter(name -> !name.equals("text")).toList(); }

        JsonNode first(String name) {
            return events.stream().filter(event -> event.name().equals(name)).findFirst().orElseThrow().data();
        }

        List<String> tools() {
            return events.stream().filter(event -> event.name().equals("tool_start")).map(event -> event.data().get("tool").asString())
                    .toList();
        }
    }

    @LocalServerPort
    int port;

    @Autowired
    MockMvcTester mvc;

    @Autowired
    MovableClock clock;

    String asha;
    Long chat;

    @BeforeEach
    void newChat() throws Exception {
        GEMINI.clear();
        chat = null;
        asha = TestUsers.bearer(mvc, "veg", "Bengaluru");
    }

    Answer say(String message) throws Exception {
        return turn(Map.of("message", message));
    }

    Answer press(String type, Map<String, Object> details) throws Exception {
        Map<String, Object> action = new java.util.HashMap<>(details);
        action.put("type", type);
        return turn(Map.of("action", action));
    }

    Answer turn(Map<String, Object> request) throws Exception {
        Map<String, Object> body = new java.util.HashMap<>(request);
        if (chat != null) {
            body.put("conversation_id", chat);
        }
        HttpResponse<String> response = post(body);
        assertThat(response.statusCode()).as(response.body()).isEqualTo(200);
        List<Event> events = new ArrayList<>();
        for (String block : response.body().split("\n\n")) {
            String name = block.lines().filter(line -> line.startsWith("event:")).findFirst().orElseThrow().substring(6);
            String data = block.lines().filter(line -> line.startsWith("data:")).map(line -> line.substring(5))
                    .collect(Collectors.joining("\n"));
            events.add(new Event(name, JSON.readTree(data)));
        }
        Answer answer = new Answer(events);
        chat = answer.first("start").get("conversation_id").asLong();
        return answer;
    }

    HttpResponse<String> post(Map<String, Object> body) throws Exception {
        HttpRequest request = HttpRequest.newBuilder(URI.create("http://localhost:" + port + "/api/chat"))
                .header("Authorization", asha).header("Content-Type", "application/json")
                .POST(BodyPublishers.ofString(JSON.writeValueAsString(body))).build();
        try (HttpClient client = HttpClient.newHttpClient()) {
            return client.send(request, BodyHandlers.ofString());
        }
    }

    String lastRequest() { return GEMINI.requests.getLast().toString(); }
}
