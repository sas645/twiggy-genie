package com.twiggy.genie;

import com.twiggy.account.Language;
import com.twiggy.catalog.Catalog;
import com.twiggy.catalog.Dish;
import com.twiggy.catalog.DishSafety;
import com.twiggy.common.Refusal;
import com.twiggy.common.RefusalBody;
import com.twiggy.common.RefusalCode;
import com.twiggy.profile.Profile;
import io.modelcontextprotocol.client.McpClient;
import io.modelcontextprotocol.client.McpSyncClient;
import io.modelcontextprotocol.client.transport.HttpClientStreamableHttpTransport;
import io.modelcontextprotocol.spec.McpSchema.CallToolRequest;
import io.modelcontextprotocol.spec.McpSchema.CallToolResult;
import io.modelcontextprotocol.spec.McpSchema.TextContent;
import java.net.http.HttpRequest;
import java.time.Duration;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.stream.Stream;
import org.jspecify.annotations.Nullable;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.ai.mcp.McpToolNamePrefixGenerator;
import org.springframework.ai.mcp.SyncMcpToolCallbackProvider;
import org.springframework.ai.tool.ToolCallback;
import org.springframework.ai.tool.definition.ToolDefinition;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;
import tools.jackson.databind.node.ArrayNode;
import tools.jackson.databind.node.ObjectNode;

/**
 * Genie's hands for one turn: a normal MCP client of our own /mcp, signed in as the person who is chatting. Around every
 * call it shows the step in the browser and applies the limits typed in the chat. All other rules are on the server.
 */
class GenieTools implements AutoCloseable {

    /** What a tool answered: a result, or the "error" part of a refusal. */
    record Answer(JsonNode json, boolean refused) {
        String code() { return refused ? json.path("code").asString("") : "OK"; }

        String message() { return json.path("message").asString("Something went wrong."); }

        int total() { return json.path("total").asInt(); }

        int minutes() { return json.path("eta_minutes").asInt(); }
    }

    private static final Logger LOG = LoggerFactory.getLogger(GenieTools.class);
    private static final int MOST_CALLS = 8;
    private static final int DISHES_SHOWN = 5;
    private static final int RESTAURANTS_FOR_THE_MODEL = 5;
    private static final JsonMapper JSON = JsonMapper.shared();

    private final McpSyncClient mcp;
    private final Catalog catalog;
    private final SaidLimits said;
    private final Language language;
    private final ChatEvents events;
    private final Reply reply;

    private final List<String> steps = new ArrayList<>();
    private int modelCalls;
    private boolean cartChanged;
    private @Nullable Answer preview;           // of the cart as it is now; a change of the cart ends it
    private List<ObjectNode> dishes = List.of();
    private @Nullable JsonNode menu;            // the last menu that was opened
    private @Nullable JsonNode plan;            // a meal for a group that waits for "put it on my plate"
    private @Nullable String otherKitchen;      // a dish that wasn't added because the cart has another restaurant
    private @Nullable String placedOrder;
    private Map<String, Object> lastSearch = Map.of();
    private List<JsonNode> closest = List.of();

    GenieTools(int port, String token, Catalog catalog, SaidLimits said, Language language, ChatEvents events, Reply reply) {
        this.language = language;
        var transport = HttpClientStreamableHttpTransport.builder("http://localhost:" + port).endpoint("/mcp")
                .requestBuilder(HttpRequest.newBuilder().header("Authorization", "Bearer " + token))
                .openConnectionOnStartup(false)
                .build();
        this.mcp = McpClient.sync(transport).requestTimeout(Duration.ofSeconds(10)).build();
        this.catalog = catalog;
        this.said = said;
        this.events = events;
        this.reply = reply;
        mcp.initialize();
    }

    /** The tools as the model sees them. It never gets place_order: only code places an order, after the person's yes. */
    List<ToolCallback> forTheModel() {
        ToolCallback[] listed = SyncMcpToolCallbackProvider.builder().mcpClients(mcp)
                .toolFilter((server, tool) -> !tool.name().equals("place_order"))
                .toolNamePrefixGenerator(McpToolNamePrefixGenerator.noPrefix())
                .build().getToolCallbacks();
        return Stream.of(listed).<ToolCallback>map(tool -> new ModelTool(tool.getToolDefinition())).toList();
    }

    /** One call, whoever wants it: the model, a button, or the code that places the order. */
    Answer call(String tool, Map<String, Object> args) {
        String id = tool + "-" + steps.size();
        events.send("tool_start", Map.of("id", id, "tool", tool, "args", args));
        long start = System.nanoTime();
        Answer answer = checked(tool, ask(tool, args));
        long millis = (System.nanoTime() - start) / 1_000_000;

        Map<String, Object> end = new HashMap<>(Map.of("id", id, "tool", tool, "ok", !answer.refused(), "ms", millis));
        catalog.dish(String.valueOf(args.get("dish_id"))).ifPresent(dish -> end.put("dish", dish.name()));
        if (tool.equals("search_restaurants") && !answer.refused() && !said.limitsFood()) {
            end.put("found", answer.json().path("total_matches"));
            end.put("hidden", answer.json().path("hidden_by_profile"));
        }
        if (answer.refused()) {
            end.put("code", answer.code());
            end.put("message", answer.message());
            end.put("details", answer.json().path("details"));
        }
        events.send("tool_end", end);
        reply.breakLine();
        steps.add(tool + " " + args + " -> " + (answer.refused() ? answer.code() + ": " + answer.message() : "ok"));
        remember(tool, args, answer);
        return answer;
    }

    private Answer ask(String tool, Map<String, Object> args) {
        Refusal tooRisky = refusalFor(tool, args);
        if (tooRisky != null) {
            return refused(tooRisky);
        }
        try {
            CallToolResult result = mcp.callTool(CallToolRequest.builder(tool).arguments(widened(tool, args)).build());
            JsonNode json = JSON.readTree(((TextContent) result.content().getFirst()).text());
            boolean refused = Boolean.TRUE.equals(result.isError());
            return new Answer(refused ? json.path("error") : json, refused);
        } catch (RuntimeException problem) {
            LOG.error("Genie could not call {}", tool, problem);
            return refused(new Refusal(RefusalCode.INTERNAL_ERROR, "The shop didn't answer."));
        }
    }

    // ---- the limits typed in this chat ----

    private @Nullable Refusal refusalFor(String tool, Map<String, Object> args) {
        if (!tool.equals("add_to_cart")) {
            return null;
        }
        return catalog.dish(String.valueOf(args.get("dish_id"))).map(this::refusalFor).orElse(null);
    }

    /** The first of these dishes that the person has ruled out in the chat, or null. */
    @Nullable Refusal ruledOut(List<String> dishIds) {
        return dishIds.stream().flatMap(id -> catalog.dish(id).stream()).map(this::refusalFor).filter(Objects::nonNull)
                .findFirst().orElse(null);
    }

    private @Nullable Refusal refusalFor(Dish dish) {
        List<String> conflicts = said.conflicts(dish);
        if (conflicts.isEmpty()) {
            return null;
        }
        boolean allergen = conflicts.getFirst().startsWith("ALLERGEN");
        String what = allergen ? "contains " + conflicts.getFirst().substring("ALLERGEN:".length()).replace('_', ' ')
                : "isn't " + said.diet();
        return new Refusal(allergen ? RefusalCode.ALLERGEN_CONFLICT : RefusalCode.DIET_CONFLICT,
                dish.name() + " " + what + ", which you ruled out in this chat.", Map.of("reasons", conflicts));
    }

    /** Ask for more restaurants than we need when some dishes are going to be taken out afterwards. */
    private Map<String, Object> widened(String tool, Map<String, Object> args) {
        if (tool.equals("plan_meal")) {
            return withSaidLimits(args);
        }
        if (!tool.equals("search_restaurants") || !said.limitsFood()) {
            return args;
        }
        Map<String, Object> wider = new HashMap<>(args);
        wider.put("limit", 20);
        if (said.diet() != null && !said.diet().equals("eggetarian")) {
            wider.put("veg_only", true);
        }
        return wider;
    }

    /** A plan can't be filtered afterwards, so the planner has to know what was typed in the chat. */
    private Map<String, Object> withSaidLimits(Map<String, Object> args) {
        Map<String, Object> strict = new HashMap<>(args);
        List<Object> forEveryone = new ArrayList<>(args.get("for_everyone") instanceof List<?> list ? list : List.of());
        said.allergens().forEach(allergen -> forEveryone.add("no " + allergen));
        if (said.diet() != null) {
            forEveryone.add(said.diet());
        }
        strict.put("for_everyone", forEveryone);
        if (said.money() != null) {
            strict.putIfAbsent("max_total", said.money());
        }
        return strict;
    }

    private Answer checked(String tool, Answer answer) {
        if (answer.refused()) {
            return answer;
        }
        return switch (tool) {
            case "search_restaurants" -> onlyWhatFits(answer);
            case "get_menu" -> {
                for (JsonNode dish : answer.json().path("dishes")) {
                    List<String> conflicts = conflictsOf(dish);
                    if (!conflicts.isEmpty()) {
                        ((ObjectNode) dish).put("allowed_for_you", false).set("blocked_reasons", JSON.valueToTree(conflicts));
                    }
                }
                yield answer;
            }
            case "preview_order" -> {       // "I'm vegetarian", said when the chicken was already in the cart
                Refusal ruledOut = ruledOut(answer.json().path("items").valueStream()
                        .map(line -> line.path("dish_id").asString()).toList());
                yield ruledOut == null ? answer : refused(ruledOut);
            }
            default -> answer;
        };
    }

    private Answer onlyWhatFits(Answer answer) {
        ArrayNode fitting = JSON.createArrayNode();
        for (JsonNode restaurant : answer.json().path("results")) {
            ArrayNode kept = JSON.createArrayNode();
            restaurant.path("dishes").forEach(dish -> {
                if (conflictsOf(dish).isEmpty()) {
                    kept.add(dish);
                }
            });
            if (!kept.isEmpty() && (!said.limitsFood() || fitting.size() < RESTAURANTS_FOR_THE_MODEL)) {
                ((ObjectNode) restaurant).set("dishes", kept);
                fitting.add(restaurant);
            }
        }
        ((ObjectNode) answer.json()).set("results", fitting);
        return answer;
    }

    private List<String> conflictsOf(JsonNode dish) {
        return catalog.dish(dish.path("dish_id").asString()).map(said::conflicts).orElse(List.of());
    }

    private static Answer refused(Refusal refusal) {
        return new Answer(JSON.valueToTree(RefusalBody.of(refusal)).path("error"), true);
    }

    // ---- what the turn has to know afterwards ----

    /** The id of the order that this turn placed, or null. */
    @Nullable String placedOrder() { return placedOrder; }

    private void remember(String tool, Map<String, Object> args, Answer answer) {
        if (answer.refused()) {
            if (answer.code().equals(RefusalCode.CART_HAS_OTHER_RESTAURANT.name())) {
                otherKitchen = String.valueOf(args.get("dish_id"));
            }
            return;
        }
        switch (tool) {
            case "add_to_cart", "update_cart_item" -> {
                cartChanged = true;
                preview = null;
                otherKitchen = null;
                events.send("cart", answer.json());
            }
            case "preview_order" -> preview = answer;
            case "place_order" -> {
                placedOrder = answer.json().path("order_id").asString();
                events.send("order", answer.json());
            }
            case "cancel_order" -> events.send("order", answer.json());
            case "search_restaurants" -> {
                lastSearch = args;
                pickDishes(answer);
                // what was typed in the chat takes out more dishes afterwards, and closest knows nothing about that
                closest = dishes.isEmpty() && said.allergens().isEmpty() ? answer.json().path("closest").valueStream().toList() : List.of();
            }
            case "get_menu" -> menu = answer.json();
            case "plan_meal" -> plan = answer.json();
            default -> { }
        }
    }

    /** The dishes of a menu that this person may eat, as the pictures need them. The best-rated come first. */
    List<ObjectNode> fitting(JsonNode menu) {
        return menu.path("dishes").valueStream()
                .filter(dish -> dish.path("allowed_for_you").asBoolean() && conflictsOf(dish).isEmpty())
                .sorted(Comparator.comparingDouble((JsonNode dish) -> dish.path("rating").asDouble()).reversed()
                        .thenComparing(dish -> dish.path("price").asInt()))
                .map(dish -> ((ObjectNode) dish).deepCopy()
                        .put("restaurant_id", menu.path("restaurant_id").asString())
                        .put("restaurant_name", menu.path("name").asString()))
                .toList();
    }

    /** The pictures under Genie's answer: the best dish of each of the first restaurants. The page opens with three. */
    private void pickDishes(Answer answer) {
        List<ObjectNode> picked = new ArrayList<>();
        for (JsonNode restaurant : answer.json().path("results")) {
            if (picked.size() == DISHES_SHOWN) {
                break;
            }
            ObjectNode dish = ((ObjectNode) restaurant.path("dishes").get(0)).deepCopy();
            picked.add(dish.put("restaurant_id", restaurant.path("restaurant_id").asString())
                    .put("restaurant_name", restaurant.path("name").asString()));
        }
        dishes = picked;
        ((ObjectNode) answer.json()).set("shown_to_user",
                JSON.valueToTree(picked.stream().map(dish -> dish.path("dish_id").asString()).toList()));
    }

    /** May this dish not be ordered, because of the profile or of something typed in the chat? */
    boolean isBlocked(Profile profile, String dishId) {
        return catalog.dish(dishId).filter(dish -> !DishSafety.conflicts(profile, dish).isEmpty() || !said.conflicts(dish).isEmpty())
                .isPresent();
    }

    Optional<String> restaurantOf(String dishId) { return catalog.dish(dishId).map(Dish::restaurantId); }

    /** Pictures that didn't come from a search in this turn. The chat's memory must know them as well. */
    void showAgain(List<ObjectNode> pictures) { dishes = pictures; }

    boolean cartChanged() { return cartChanged; }

    @Nullable Answer preview() { return preview; }

    /** The preview is on the screen now, so nobody has to show it again. */
    void hidePreview() { preview = null; }

    List<ObjectNode> dishes() { return dishes; }

    @Nullable JsonNode menu() { return menu; }

    @Nullable JsonNode plan() { return plan; }

    @Nullable String otherKitchen() { return otherKitchen; }

    Map<String, Object> lastSearch() { return lastSearch; }

    List<JsonNode> closest() { return closest; }

    /** What was called in this turn, for a second model that has to go on where the first one stopped. */
    List<String> steps() { return steps; }

    boolean isTired() { return modelCalls > MOST_CALLS; }

    @Override
    public void close() { mcp.close(); }

    /** One tool as the model sees it: the same name and arguments, and the server's own answer, a refusal too. */
    private final class ModelTool implements ToolCallback {

        private static final String CARD = "The app shows this preview as a card and waits for the user's yes. Don't list it "
                + "again: ask \"%s\".";
        private static final String OVER_THE_LIMIT = "The total is above the ₹%d the user asked for in this chat. The app asks "
                + "them about it now. Add nothing.";
        private static final String ENOUGH = "{\"error\":{\"code\":\"TOO_MANY_STEPS\",\"message\":\"No more tools in this "
                + "turn.\",\"hint\":\"Answer the user with what you know.\"}}";

        private final ToolDefinition definition;

        ModelTool(ToolDefinition definition) {
            this.definition = definition;
        }

        @Override
        public ToolDefinition getToolDefinition() { return definition; }

        @Override
        @SuppressWarnings("unchecked")
        public String call(String input) {
            modelCalls++;
            if (modelCalls > MOST_CALLS + 3) {
                throw new IllegalStateException("The model doesn't stop calling tools");
            }
            if (modelCalls > MOST_CALLS) {
                return ENOUGH;
            }
            Map<String, Object> args = input.isBlank() ? Map.of() : JSON.readValue(input, Map.class);
            Answer answer = GenieTools.this.call(definition.name(), args);
            if (answer.refused()) {
                return JSON.writeValueAsString(Map.of("error", answer.json()));
            }
            if (definition.name().equals("preview_order")) {
                return ((ObjectNode) answer.json()).deepCopy()
                        .put("next_step", said.isAboveMoney(answer.total()) ? OVER_THE_LIMIT.formatted(said.money()) : CARD.formatted(OrderQuestion.inWords(language)))
                        .toString();
            }
            return answer.json().toString();
        }
    }
}
