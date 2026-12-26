package com.twiggy.genie;

import static org.assertj.core.api.Assertions.assertThat;

import com.twiggy.TestUsers;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import tools.jackson.databind.JsonNode;

/** Changing one's mind, dead ends, and the questions people ask although no shop has a button for them. */
class BackAndForthTest extends PlayedChat {

    private static final String UPMA = "D0009";             // Rava Upma (Regular), 228 rupees, same restaurant as DOSA
    private static final String OTHER_KITCHEN = "D0151";    // Rasmalai of another restaurant in Bengaluru

    @Test
    void undoBringsTheOldCartBackAndAgainTheNewOne() throws Exception {
        press("add", Map.of("dish_id", DOSA, "quantity", 2));
        press("add", Map.of("dish_id", UPMA));

        assertThat(cartOf(say("undo"))).isEqualTo("D0001x2");
        assertThat(cartOf(press("undo", Map.of()))).as("undo the undo").isEqualTo("D0001x2 D0009x1");
        assertThat(GEMINI.requests).isEmpty();
    }

    @Test
    void anEmptiedPlateComesBack() throws Exception {
        assertThat(say("undo").text()).isEqualTo("There is nothing to undo.");
        press("add", Map.of("dish_id", DOSA));

        Answer emptied = say("empty my cart");
        assertThat(cartOf(emptied)).isEmpty();
        assertThat(labels(emptied)).containsExactly("Undo");
        assertThat(say("yes").tools()).as("there is no order question any more").isEmpty();
        assertThat(cartOf(press("undo", Map.of()))).isEqualTo("D0001x1");
    }

    /** Without this, "undo" would bring back the cart from before the friend came. */
    @Test
    void undoDoesNotThrowAFriendsDishAway() throws Exception {
        press("add", Map.of("dish_id", DOSA));
        aFriendAdds(UPMA);

        assertThat(say("undo").text()).isEqualTo("There is nothing to undo.");
        assertThat(cartOf(press("add", Map.of("dish_id", DOSA)))).isEqualTo("D0001x2 D0009x1");
    }

    @Test
    void aFriendsDishThatComesWhileGenieThinksSurvivesUndoToo() throws Exception {
        press("add", Map.of("dish_id", DOSA));
        GEMINI.meanwhile(() -> aFriendAdds(UPMA)).thenCalls("add_to_cart", Map.of("dish_id", DOSA)).thenSays("Added.");
        say("one more of those for my sister");
        assertThat(contents()).isEqualTo("D0001x2 D0009x1");

        say("undo");
        assertThat(contents()).isEqualTo("D0001x2 D0009x1");
    }

    /** The cart as the shop has it. */
    private String contents() throws Exception {
        var answer = mvc.get().uri("/api/cart").header("Authorization", asha).exchange();
        StringBuilder text = new StringBuilder();
        JSON.readTree(answer.getResponse().getContentAsString()).get("items").forEach(line ->
                text.append(' ').append(line.get("dish_id").asString()).append('x').append(line.get("quantity").asInt()));
        return text.toString().strip();
    }

    /** The question was about 343 rupees. A yes to it must not order 571. */
    @Test
    void aFriendsDishAfterTheQuestionNeedsANewYes() throws Exception {
        press("add", Map.of("dish_id", DOSA));
        aFriendAdds(UPMA);

        Answer yes = say("yes");
        assertThat(yes.names()).doesNotContain("order").contains("preview");
        assertThat(yes.first("preview").get("total").asInt()).isEqualTo(343 + 228);
        assertThat(say("yes").first("order").get("total").asInt()).isEqualTo(343 + 228);
    }

    private void aFriendAdds(String dishId) {
        try {
            var shared = mvc.post().uri("/api/group-orders").header("Authorization", asha).exchange();
            String code = JSON.readTree(shared.getResponse().getContentAsString()).get("code").asString();
            assertThat(mvc.put().uri("/api/group-orders/" + code + "/dishes/" + dishId)
                    .header("Authorization", TestUsers.bearer(mvc, "veg", "Pune")).contentType(MediaType.APPLICATION_JSON)
                    .content("{\"quantity\": 1, \"person\": \"Ravi\"}")).hasStatusOk();
        } catch (Exception e) {
            throw new IllegalStateException(e);
        }
    }

    @Test
    void anUndoCantBringBackWhatIsNotAllowedAnyMore() throws Exception {
        asha = TestUsers.bearer(mvc, "nonveg", "Bengaluru");
        press("add", Map.of("dish_id", CHICKEN));
        press("empty", Map.of());
        GEMINI.thenSays("Good to know.");
        say("I'm vegetarian");

        Answer undone = say("undo");
        assertThat(undone.text()).startsWith("I can't bring that back: ").contains("ruled out in this chat");
        assertThat(undone.names()).doesNotContain("preview", "cart");
    }

    @Test
    void anOrderThatIsPlacedCantBeUndoneOnlyCancelled() throws Exception {
        press("add", Map.of("dish_id", DOSA));
        Answer placed = say("yes");
        assertThat(labels(placed)).containsExactly("Where is my food?", "Cancel the order");

        assertThat(say("undo").text()).isEqualTo("There is nothing to undo.");
        assertThat(say("where is my food?").text()).contains("Chaat Hub 1").contains("About ");
        Answer cancelled = say("cancel my order");
        assertThat(cancelled.first("order").get("status").asString()).isEqualTo("CANCELLED");
        assertThat(cancelled.text()).isEqualTo("Cancelled. Nothing will be delivered.");
        assertThat(say("cancel my order").text()).isEqualTo("Your last order is already cancelled.");
        assertThat(GEMINI.requests).isEmpty();
    }

    @Test
    void cancelMeansTheOpenCardAndNeverAnOlderOrder() throws Exception {
        press("add", Map.of("dish_id", DOSA));
        say("yes");
        press("add", Map.of("dish_id", UPMA));

        Answer answer = say("cancel the order");
        assertThat(answer.tools()).as("the dosa is still on its way").isEmpty();
        assertThat(answer.text()).startsWith("Okay, nothing is ordered.");
    }

    @Test
    void questionsAboutAnOrderThatDoesNotExistGetAnHonestAnswer() throws Exception {
        assertThat(say("where is my order?").text()).startsWith("You have no orders yet.");
        assertThat(say("cancel my order").text()).startsWith("Nothing is ordered");
        assertThat(say("my usual please").text()).startsWith("You haven't ordered here yet");
    }

    @Test
    void anyOldOrderCanComeAgainButOnlyOnesOwn() throws Exception {
        press("add", Map.of("dish_id", DOSA, "quantity", 2));
        String older = say("yes").first("order").get("order_id").asString();
        press("add", Map.of("dish_id", UPMA));
        assertThat(say("yes").first("order").get("placed_at").asString()).startsWith("2026-");

        Answer again = press("reorder", Map.of("order_id", older));
        assertThat(cartOf(again)).isEqualTo("D0001x2");
        assertThat(again.text()).startsWith("The same again, from Chaat Hub 1.").endsWith("Shall I place the order?");

        chat = null;
        asha = TestUsers.bearer(mvc, "veg", "Bengaluru");
        Answer stranger = press("reorder", Map.of("order_id", older));
        assertThat(stranger.text()).isEqualTo("There is no order " + older + ".");
        assertThat(stranger.names()).doesNotContain("cart", "preview");
    }

    @Test
    void theUsualIsTheLastOrderCheckedAgain() throws Exception {
        press("add", Map.of("dish_id", DOSA, "quantity", 2));
        say("yes");

        Answer again = say("same as last time");
        assertThat(cartOf(again)).isEqualTo("D0001x2");
        assertThat(again.text()).startsWith("Same as last time, from Chaat Hub 1.").endsWith("Shall I place the order?");
        assertThat(again.names()).as("still only after a yes").contains("preview");
        assertThat(say("yes").first("order").get("total").asInt()).isEqualTo(686);
    }

    @Test
    void aSecondKitchenIsAChoiceAndNotADeadEnd() throws Exception {
        press("add", Map.of("dish_id", DOSA));

        Answer refused = press("add", Map.of("dish_id", OTHER_KITCHEN));
        assertThat(refused.first("tool_end").get("code").asString()).isEqualTo("CART_HAS_OTHER_RESTAURANT");
        assertThat(refused.text()).endsWith("One order comes from one kitchen, so which one is it?");
        assertThat(labels(refused)).containsExactly("Start fresh with Rasmalai", "Keep my plate");

        Answer fresh = press("start_fresh", Map.of("dish_id", OTHER_KITCHEN));
        assertThat(cartOf(fresh)).isEqualTo("D0151x1");
        assertThat(cartOf(say("undo"))).isEqualTo("D0001x1");
    }

    @Test
    void aFreshStartThatIsRefusedLeavesTheOldCart() throws Exception {
        press("add", Map.of("dish_id", DOSA, "quantity", 3));

        Answer refused = press("start_fresh", Map.of("dish_id", CHICKEN));
        assertThat(refused.text()).endsWith("Your plate is as it was.");
        assertThat(cartOf(press("review", Map.of()), "preview")).isEqualTo("D0001x3");
    }

    @Test
    void afterADishComeMoreOfTheSameKitchen() throws Exception {
        Answer added = press("add", Map.of("dish_id", DOSA));
        JsonNode more = added.first("menu");

        assertThat(more.get("title").asString()).isEqualTo("More from Chaat Hub 1");
        assertThat(more.get("dishes")).hasSizeBetween(1, 4);
        assertThat(more.get("dishes").valueStream().map(dish -> dish.get("name").asString()))
                .noneMatch(name -> name.startsWith("Mysore Masala Dosa") || name.startsWith("Chettinad Chicken"));
        assertThat(labels(added)).containsExactly("Yes, place it", "Undo", "Whole menu");

        Answer menu = press("menu", Map.of());
        assertThat(menu.tools()).containsExactly("get_menu");
        assertThat(menu.first("menu").get("dishes").valueStream().map(dish -> dish.get("veg_type").asString()))
                .hasSizeGreaterThan(10).allMatch("veg"::equals);
    }

    @Test
    void suggestionsStayInsideTheAmountThatWasTyped() throws Exception {
        GEMINI.thenSays("What kind?");
        say("something under 600");

        press("add", Map.of("dish_id", DOSA)).first("menu").get("dishes")     // 257 rupees are left
                .forEach(dish -> assertThat(dish.get("price").asInt()).isLessThanOrEqualTo(257));
    }

    @Test
    void goingBackShowsThePicturesFromBefore() throws Exception {
        assertThat(say("go back").text()).isEqualTo("Okay. What would you like?");
        GEMINI.thenCalls("search_restaurants", Map.of("query", "dosa")).thenSays("Good dosas.");
        JsonNode first = say("dosa").first("options");
        press("add", Map.of("dish_id", DOSA));

        Answer back = say("go back");
        assertThat(back.text()).startsWith("Okay, nothing is ordered.");
        assertThat(back.first("options").valueStream().map(dish -> dish.get("dish_id")))
                .containsExactlyElementsOf(first.valueStream().map(dish -> dish.get("dish_id")).toList());
        assertThat(say("yes").tools()).isEmpty();
    }

    @Test
    void nothingFoundNamesTheLimitThatIsInTheWay() throws Exception {
        GEMINI.thenCalls("search_restaurants", Map.of("query", "dosa", "max_eta_minutes", 5)).thenSays("Nothing is that quick.");
        Answer nothing = say("a dosa in 5 minutes");
        JsonNode button = nothing.first("next").get(0);
        assertThat(button.get("label").asString()).matches("In \\d+ min instead");

        Answer found = turn(Map.of("action", button.get("action")));
        assertThat(found.first("options")).isNotEmpty();
        assertThat(GEMINI.requests).as("the button needs no AI").hasSize(2);
    }

    @Test
    void anAllergyWithoutDataIsNeverSilent() throws Exception {
        GEMINI.thenSays("What would you like?");
        assertThat(say("I'm allergic to mustard").text())
                .startsWith("I can't check dishes for mustard").endsWith("What would you like?");
    }

    @Test
    void aWarningSurvivesAModelThatStopsHalfWay() throws Exception {
        GEMINI.thenIsOutOfQuota().thenSays("What would you like?");
        assertThat(say("I'm allergic to mustard").text()).containsOnlyOnce("I can't check dishes for mustard");
    }

    @Test
    void aDishThatWasRuledOutLaterCanBeTakenOffWithOneTap() throws Exception {
        asha = TestUsers.bearer(mvc, "nonveg", "Bengaluru");
        press("add", Map.of("dish_id", CHICKEN));
        press("add", Map.of("dish_id", DOSA));
        GEMINI.thenSays("Noted.");

        Answer answer = say("oh, I'm vegetarian");
        JsonNode button = answer.first("next").get(0);
        assertThat(button.get("label").asString()).isEqualTo("Take Chettinad Chicken off");
        assertThat(cartOf(turn(Map.of("action", button.get("action"))))).isEqualTo("D0001x1");
    }

    @Test
    void whenTheAiStopsAfterChangingTheCartThePersonSeesTheCard() throws Exception {
        GEMINI.thenCalls("add_to_cart", Map.of("dish_id", DOSA));

        Answer answer = say("a mysore masala dosa");
        assertThat(answer.names()).contains("cart", "preview").doesNotContain("error");
        assertThat(answer.text()).startsWith("I had to stop half way").endsWith("Shall I place the order?");
    }

    @Test
    void aMealForAGroupGoesOnThePlateAfterAYes() throws Exception {
        press("add", Map.of("dish_id", DOSA));
        press("empty", Map.of());
        GEMINI.thenCalls("plan_meal", Map.of("people", 4, "max_total", 1200, "for_one", List.of("jain")))
                .thenSays("Dinner for four, with a Jain dish.");
        Answer planned = say("dinner for 4 under 1200, one is Jain, no peanuts for anyone");
        JsonNode plan = planned.first("plan");
        assertThat(plan.get("total").asInt()).isLessThanOrEqualTo(1200);
        assertThat(planned.names()).as("a plan changes nothing").doesNotContain("cart");
        assertThat(labels(planned)).containsExactly("Put it on my plate");

        Answer onThePlate = say("yes");
        assertThat(onThePlate.first("preview").get("total")).isEqualTo(plan.get("total"));
        assertThat(onThePlate.names()).doesNotContain("order");
        assertThat(say("yes").first("order").get("total")).isEqualTo(plan.get("total"));
    }

    @Test
    void buttonsWithMissingPartsAreRefused() throws Exception {
        for (Map<String, Object> action : List.<Map<String, Object>>of(Map.of("type", "start_fresh"), Map.of("type", "search"),
                Map.of("type", "put_on_plate"), Map.of("type", "put_on_plate", "items", List.of(Map.of("dish_id", DOSA))))) {
            assertThat(post(Map.of("action", action)).body()).contains("INVALID_MESSAGE");
        }
    }

    /** The last cart of the turn, like "D0001x2 D0009x1". */
    private static String cartOf(Answer answer) { return cartOf(answer, "cart"); }

    private static String cartOf(Answer answer, String event) {
        JsonNode cart = answer.events().stream().filter(each -> each.name().equals(event)).reduce((a, b) -> b).orElseThrow().data();
        return String.join(" ", cart.get("items").valueStream()
                .map(line -> line.get("dish_id").asString() + "x" + line.get("quantity").asInt()).sorted().toList());
    }

    private static List<String> labels(Answer answer) {
        return answer.first("next").valueStream().map(button -> button.get("label").asString()).toList();
    }
}
