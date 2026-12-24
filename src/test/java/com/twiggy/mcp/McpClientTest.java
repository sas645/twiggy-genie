package com.twiggy.mcp;

import static org.assertj.core.api.Assertions.assertThat;

import com.twiggy.MovableClock;
import com.twiggy.TestUsers;
import io.modelcontextprotocol.client.McpClient;
import io.modelcontextprotocol.client.McpSyncClient;
import io.modelcontextprotocol.client.transport.HttpClientStreamableHttpTransport;
import io.modelcontextprotocol.spec.McpSchema.CallToolRequest;
import io.modelcontextprotocol.spec.McpSchema.CallToolResult;
import io.modelcontextprotocol.spec.McpSchema.TextContent;
import java.net.http.HttpRequest;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.SpringBootTest.WebEnvironment;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.test.web.servlet.assertj.MockMvcTester;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

/** Comes in the way a real assistant does: the official Java client, over HTTP, to a running server. */
@SpringBootTest(webEnvironment = WebEnvironment.RANDOM_PORT)
@AutoConfigureMockMvc
@Import(MovableClock.class)
class McpClientTest {

    @LocalServerPort
    int port;

    @Autowired
    MockMvcTester mvc;

    @Autowired
    MovableClock clock;

    private final JsonMapper json = JsonMapper.builder().build();
    private final List<McpSyncClient> clients = new ArrayList<>();

    @AfterEach
    void disconnect() {
        clients.forEach(McpSyncClient::close);
    }

    @Test
    void aWholeOrderFromSearchToTheDoor() throws Exception {
        McpSyncClient asha = connect("veg", "peanut");
        assertThat(asha.listTools().tools()).hasSize(10);

        JsonNode dish = call(asha, "search_restaurants", Map.of("query", "dosa", "limit", 1))
                .get("results").get(0).get("dishes").get(0);
        call(asha, "add_to_cart", Map.of("dish_id", dish.get("dish_id").asString(), "quantity", 2));
        JsonNode preview = call(asha, "preview_order", Map.of());
        JsonNode order = call(asha, "place_order", Map.of("confirmation_id", preview.get("confirmation_id").asString()));

        assertThat(order.get("status").asString()).isEqualTo("PLACED");
        assertThat(order.get("total").asInt()).isEqualTo(2 * dish.get("price").asInt());
        clock.advance(89);
        assertThat(call(asha, "track_order", Map.of()).get("status").asString()).isEqualTo("ACCEPTED");
        clock.advance(1 + order.get("eta_minutes").asInt() * 60 / 10);      // after 90 seconds it runs 10 times faster
        JsonNode delivered = call(asha, "track_order", Map.of("order_id", order.get("order_id").asString()));
        assertThat(delivered.get("status").asString()).isEqualTo("DELIVERED");
        assertThat(delivered.get("minutes_remaining").asInt()).isZero();
    }

    @Test
    void anOldPreviewPlacesNothing() throws Exception {
        McpSyncClient asha = connect("veg");
        call(asha, "add_to_cart", Map.of("dish_id", "D0001"));
        String yes = call(asha, "preview_order", Map.of()).get("confirmation_id").asString();
        clock.advance(301);

        assertThat(call(asha, "place_order", Map.of("confirmation_id", yes)).get("code").asString())
                .isEqualTo("CONFIRMATION_EXPIRED");
        assertThat(call(asha, "track_order", Map.of()).get("code").asString()).isEqualTo("ORDER_NOT_FOUND");
    }

    @Test
    void theOrderOfSomeoneElseDoesNotExist() throws Exception {
        McpSyncClient asha = connect("veg"), ravi = connect("veg");
        call(asha, "add_to_cart", Map.of("dish_id", "D0001"));
        Map<String, Object> yes = Map.of("confirmation_id", call(asha, "preview_order", Map.of()).get("confirmation_id").asString());

        assertThat(call(ravi, "place_order", yes).get("code").asString()).isEqualTo("CONFIRMATION_NOT_FOUND");
        Map<String, Object> order = Map.of("order_id", call(asha, "place_order", yes).get("order_id").asString());
        assertThat(call(ravi, "track_order", order).get("code").asString()).isEqualTo("ORDER_NOT_FOUND");
        assertThat(call(ravi, "cancel_order", order).get("code").asString()).isEqualTo("ORDER_NOT_FOUND");
        assertThat(call(asha, "cancel_order", order).get("status").asString()).isEqualTo("CANCELLED");
    }

    private McpSyncClient connect(String diet, String... allergens) throws Exception {
        String bearer = TestUsers.bearer(mvc, diet, "Bengaluru", allergens);
        var transport = HttpClientStreamableHttpTransport.builder("http://localhost:" + port).endpoint("/mcp")
                .requestBuilder(HttpRequest.newBuilder().header("Authorization", bearer)).build();
        // with this switch the client compares every answer with the promised output schema, like the TypeScript client
        McpSyncClient client = McpClient.sync(transport).enableCallToolSchemaCaching(true).build();
        client.initialize();
        clients.add(client);
        return client;
    }

    /** The answer of a tool, or the inside of its error. */
    private JsonNode call(McpSyncClient client, String tool, Map<String, Object> arguments) {
        CallToolResult result = client.callTool(new CallToolRequest(tool, arguments));
        JsonNode answer = json.readTree(((TextContent) result.content().get(0)).text());
        return Boolean.TRUE.equals(result.isError()) ? answer.get("error") : answer;
    }
}
