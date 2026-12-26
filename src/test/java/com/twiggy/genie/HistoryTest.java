package com.twiggy.genie;

import static org.assertj.core.api.Assertions.assertThat;

import com.twiggy.TestUsers;
import java.nio.charset.StandardCharsets;
import java.util.Map;
import org.junit.jupiter.api.Test;
import tools.jackson.databind.JsonNode;

/** Old chats: the person finds them again and can go on, and nobody else can. */
class HistoryTest extends PlayedChat {

    @Test
    void theNewestChatComesFirstWithItsFirstLineAsTheTitle() throws Exception {
        assertThat(get("/api/conversations")).isEmpty();
        say("empty my cart");
        Long first = chat;
        say("undo");
        chat = null;
        press("add", Map.of("dish_id", DOSA));

        JsonNode chats = get("/api/conversations");
        assertThat(chats.valueStream().map(one -> one.get("title").asString()))
                .containsExactly("Add Mysore Masala Dosa", "empty my cart");
        assertThat(chats.get(1).get("conversation_id").asLong()).isEqualTo(first);
        assertThat(chats.get(0).get("last_at").asString()).isNotBlank();
        assertThat(chats.get(0).get("last_words").asString()).endsWith("Shall I place the order?");

        chat = first;
        say("empty my cart");
        assertThat(get("/api/conversations").get(0).get("conversation_id").asLong()).as("it was used last").isEqualTo(first);
    }

    @Test
    void aChatKnowsTheOrdersThatWerePlacedInIt() throws Exception {
        press("add", Map.of("dish_id", DOSA));
        assertThat(get("/api/conversations").get(0).get("order_ids")).as("a card is no order").isEmpty();
        String first = say("yes").first("order").get("order_id").asString();
        press("add", Map.of("dish_id", DOSA));
        String second = say("yes").first("order").get("order_id").asString();
        say("cancel my order");
        Long ordered = chat;
        chat = null;
        say("undo");

        JsonNode chats = get("/api/conversations");
        assertThat(chats.get(0).get("order_ids")).isEmpty();
        assertThat(chats.get(1).get("conversation_id").asLong()).isEqualTo(ordered);
        assertThat(chats.get(1).get("order_ids").valueStream().map(JsonNode::asString)).containsExactly(first, second);
        assertThat(get("/api/orders").valueStream().map(order -> order.get("order_id").asString())).containsExactly(second, first);
    }

    @Test
    void anOrderAbove2000BelongsToItsChatOnlyAfterTheSecondYes() throws Exception {
        press("add", Map.of("dish_id", DOSA, "quantity", 7));
        say("yes");
        assertThat(get("/api/conversations").get(0).get("order_ids")).isEmpty();
        say("yes");
        assertThat(get("/api/conversations").get(0).get("order_ids")).hasSize(1);
    }

    @Test
    void anOldChatHasNoNotesForTheAiInIt() throws Exception {
        GEMINI.thenCalls("search_restaurants", Map.of("query", "dosa")).thenSays("These fit you.");
        say("a dosa please");
        press("menu", Map.of("restaurant_id", "R001"));
        press("search", Map.of("filters", Map.of("query", "dosa")));

        JsonNode lines = get("/api/conversations/" + chat);
        assertThat(lines.valueStream().filter(line -> line.get("role").asString().equals("user")).map(line -> line.get("text").asString()))
                .containsExactly("a dosa please", "Opened the menu of Chaat Hub 1", "Searched again");
        assertThat(lines.get(1).get("text").asString()).isEqualTo("These fit you.");
        assertThat(lines.get(1).get("dishes").valueStream().map(JsonNode::asString)).isNotEmpty()
                .allMatch(dish -> dish.matches("[^\\[\\]]+ ₹\\d+ from [^\\[\\]]+"));
        assertThat(lines.toString()).doesNotContain("shown as pictures", "[pressed");
    }

    @Test
    void aPlanIsReadableToo() throws Exception {
        GEMINI.thenCalls("plan_meal", Map.of("people", 2)).thenSays("One dish for each of you.");
        say("dinner for 2");

        JsonNode dishes = get("/api/conversations/" + chat).get(1).get("dishes");
        assertThat(dishes.valueStream().map(JsonNode::asString)).isNotEmpty().allMatch(dish -> dish.matches("\\d+ × \\D.+"));
    }

    @Test
    void nobodyElseCanReadAChat() throws Exception {
        press("add", Map.of("dish_id", DOSA));
        String mine = asha;
        asha = TestUsers.bearer(mvc, "veg", "Bengaluru");

        assertThat(get("/api/conversations")).isEmpty();
        assertThat(mvc.get().uri("/api/conversations/" + chat).header("Authorization", asha)).hasStatus(404)
                .bodyText().contains("CONVERSATION_NOT_FOUND");
        assertThat(mvc.get().uri("/api/conversations")).hasStatus(401);
        assertThat(mvc.get().uri("/api/conversations/" + chat).header("Authorization", mine)).hasStatus(200);
    }

    @Test
    void aYesInAnOldChatNeverOrdersAnOldCart() throws Exception {
        press("add", Map.of("dish_id", DOSA));
        Long old = chat;
        chat = null;
        press("set_quantity", Map.of("dish_id", DOSA, "quantity", 3));
        chat = old;

        Answer changed = say("yes");
        assertThat(changed.names()).contains("preview").doesNotContain("order");
        clock.advance(600);
        Answer late = say("yes");
        assertThat(late.names()).as("the card is too old").contains("preview").doesNotContain("order");
        assertThat(say("yes").names()).contains("order");
    }

    @Test
    void undoBelongsToTheChatThatChangedTheCartLast() throws Exception {
        press("add", Map.of("dish_id", DOSA));
        Long old = chat;
        chat = null;
        press("add", Map.of("dish_id", DOSA));
        chat = old;

        assertThat(say("undo").text()).isEqualTo("There is nothing to undo.");
    }

    private JsonNode get(String path) throws Exception {
        var answer = mvc.get().uri(path).header("Authorization", asha).exchange();
        assertThat(answer).hasStatus(200);
        return JSON.readTree(answer.getResponse().getContentAsString(StandardCharsets.UTF_8));
    }
}
