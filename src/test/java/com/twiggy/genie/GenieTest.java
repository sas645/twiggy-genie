package com.twiggy.genie;

import static org.assertj.core.api.Assertions.assertThat;

import com.twiggy.TestUsers;
import java.net.http.HttpResponse;
import java.util.Map;
import org.junit.jupiter.api.Test;
import tools.jackson.databind.JsonNode;

/** The normal way through a chat, the yes in all its forms, and what happens when the AI fails. */
class GenieTest extends PlayedChat {

    @Test
    void searchesOffersPicturesAndOrdersAfterAYes() throws Exception {
        GEMINI.thenCalls("search_restaurants", Map.of("query", "dosa")).thenSays("Three good dosas. ", "I'd pick the first.");
        Answer offer = say("I want a dosa");
        assertThat(offer.names()).containsExactly("start", "tool_start", "tool_end", "options", "done");
        assertThat(offer.text()).isEqualTo("Three good dosas. I'd pick the first.");
        assertThat(offer.first("options")).hasSize(2);
        assertThat(offer.first("done").get("model").asString()).isEqualTo("one");

        GEMINI.thenCalls("add_to_cart", Map.of("dish_id", DOSA)).thenCalls("preview_order", Map.of())
                .thenSays("On your plate. Shall I place the order?");
        Answer added = say("the first one");
        assertThat(added.names()).contains("cart", "preview");
        assertThat(added.text()).isEqualTo("On your plate. Shall I place the order?");
        assertThat(lastRequest()).as("the chat's memory").contains("shown as pictures");

        Answer placed = say("yes");
        assertThat(placed.tools()).containsExactly("place_order");
        assertThat(placed.first("order").get("status").asString()).isEqualTo("PLACED");
        assertThat(placed.first("done").get("model").isNull()).as("a yes needs no AI").isTrue();
    }

    @Test
    void theModelNeverSeesPlaceOrder() throws Exception {
        GEMINI.thenSays("Hello, what would you like?");
        say("hi");

        String tools = GEMINI.requests.getFirst().get("tools").toString();
        assertThat(tools).contains("preview_order", "add_to_cart").doesNotContain("\"place_order\"");
    }

    @Test
    void buttonsWorkWithoutTheAi() throws Exception {
        Answer added = press("add", Map.of("dish_id", DOSA, "quantity", 1));
        assertThat(added.names()).contains("cart", "preview");
        assertThat(added.text()).startsWith("It's on your plate. ₹343, with you in about ").endsWith("Shall I place the order?");

        Answer placed = press("confirm", Map.of("confirmation_id", added.first("preview").get("confirmation_id").asString()));
        assertThat(placed.first("order").get("total").asInt()).isEqualTo(343);
        assertThat(GEMINI.requests).isEmpty();
    }

    @Test
    void aSecondClickDoesNotOrderTwice() throws Exception {
        String yes = press("add", Map.of("dish_id", DOSA)).first("preview").get("confirmation_id").asString();
        String first = press("confirm", Map.of("confirmation_id", yes)).first("order").get("order_id").asString();

        Answer again = press("confirm", Map.of("confirmation_id", yes));
        assertThat(again.first("order").get("order_id").asString()).isEqualTo(first);
        assertThat(again.text()).contains("already placed");
    }

    @Test
    void aYesToAnotherQuestionOrdersNothing() throws Exception {
        press("add", Map.of("dish_id", DOSA));
        GEMINI.thenSays("A bit. Want a milder one?");
        say("is it spicy?");
        GEMINI.thenSays("Then the plain one.");

        Answer answer = say("yes");
        assertThat(answer.tools()).as("this yes was for the milder dish").isEmpty();
        assertThat(answer.text()).as("and now the order question is asked again").endsWith(
                "Your cart is still ready: ₹343. Shall I place the order?");
        assertThat(say("yes").names()).contains("order");
    }

    @Test
    void aNoOrdersNothingAndEndsTheQuestion() throws Exception {
        press("add", Map.of("dish_id", DOSA));
        assertThat(say("no").text()).startsWith("Okay, nothing is ordered.");

        GEMINI.thenSays("Yes to what?");
        assertThat(say("yes").tools()).isEmpty();
    }

    @Test
    void above2000NeedsTwoYeses() throws Exception {
        press("add", Map.of("dish_id", DOSA, "quantity", 6));

        Answer first = say("yes");
        assertThat(first.names()).contains("second_yes").doesNotContain("order");
        assertThat(first.text()).isEqualTo("That's ₹2,058. Anything above ₹2,000 needs a second yes from you. Still good?");
        assertThat(say("yes").first("order").get("total").asInt()).isEqualTo(2058);
    }

    @Test
    void aCardThatIsTooOldOrChangedIsReplaced() throws Exception {
        String old = press("add", Map.of("dish_id", DOSA)).first("preview").get("confirmation_id").asString();
        press("set_quantity", Map.of("dish_id", DOSA, "quantity", 2));
        Answer changed = press("confirm", Map.of("confirmation_id", old));
        assertThat(changed.names()).contains("preview").doesNotContain("order");
        assertThat(changed.first("preview").get("total").asInt()).isEqualTo(686);

        clock.advance(301);
        Answer late = say("yes");
        assertThat(late.text()).startsWith("That card is older than 5 minutes");
        assertThat(late.names()).contains("preview").doesNotContain("order");
    }

    @Test
    void anAmountTypedInTheChatIsAskedAboutFirst() throws Exception {
        GEMINI.thenCalls("add_to_cart", Map.of("dish_id", DOSA)).thenCalls("preview_order", Map.of()).thenSays("Added.");
        Answer tooMuch = say("a dosa under 300");
        assertThat(tooMuch.names()).doesNotContain("preview");
        assertThat(tooMuch.text()).endsWith("That's ₹343, above the ₹300 you asked for. Keep it, or shall I find something cheaper?");

        Answer kept = say("yes");
        assertThat(kept.names()).as("this yes only shows the card").contains("preview").doesNotContain("order");
        assertThat(say("yes").names()).contains("order");
    }

    @Test
    void theButtonAnswersTheMoneyQuestionToo() throws Exception {
        GEMINI.thenSays("What kind of food?");
        say("something under 300");
        assertThat(press("add", Map.of("dish_id", DOSA)).names()).as("343 is above 300").doesNotContain("preview");

        Answer kept = press("review", Map.of());
        assertThat(kept.names()).contains("preview").doesNotContain("order");
        assertThat(say("yes").names()).contains("order");
    }

    @Test
    void foodRuledOutInTheChatIsRefusedAndNotOffered() throws Exception {
        asha = TestUsers.bearer(mvc, "nonveg", "Bengaluru");        // the profile allows everything
        GEMINI.thenCalls("search_restaurants", Map.of("query", "chicken"))
                .thenCalls("add_to_cart", Map.of("dish_id", LEMON_RICE_WITH_PEANUT))
                .thenCalls("add_to_cart", Map.of("dish_id", CHICKEN)).thenSays("Nothing fits.");

        Answer answer = say("I'm vegetarian, no peanuts");
        assertThat(answer.names()).doesNotContain("cart", "options");
        assertThat(answer.events().stream().filter(event -> event.name().equals("tool_end"))
                .map(event -> event.data().path("code").asString("OK"))).containsExactly("OK", "ALLERGEN_CONFLICT", "DIET_CONFLICT");
        assertThat(press("add", Map.of("dish_id", CHICKEN)).names()).as("the button too").doesNotContain("cart");
    }

    @Test
    void theStepsTellTheScreenWhatWasFoundAndWhatWasRefused() throws Exception {
        JsonNode refused = press("add", Map.of("dish_id", CHICKEN)).first("tool_end");
        assertThat(refused.get("dish").asString()).isNotBlank();
        assertThat(refused.at("/details/reasons/0").asString()).isEqualTo("DIET:veg");

        GEMINI.thenCalls("search_restaurants", Map.of("query", "chicken")).thenSays("None for you.");
        JsonNode searched = say("chicken please").first("tool_end");
        assertThat(searched.get("found").asInt()).isZero();
        assertThat(searched.at("/hidden/DIET:veg").asInt()).isPositive();
    }

    @Test
    void aLimitTypedLateStopsTheOrder() throws Exception {
        asha = TestUsers.bearer(mvc, "nonveg", "Bengaluru");
        press("add", Map.of("dish_id", CHICKEN));
        GEMINI.thenCalls("preview_order", Map.of()).thenSays("The chicken has to go.");

        Answer answer = say("oh wait, I'm vegetarian");
        assertThat(answer.names()).doesNotContain("preview", "order");
        assertThat(answer.text()).isEqualTo("The chicken has to go.");
    }

    @Test
    void theOldCardDoesNotOrderFoodThatWasRuledOutLater() throws Exception {
        asha = TestUsers.bearer(mvc, "nonveg", "Bengaluru");
        String card = press("add", Map.of("dish_id", CHICKEN)).first("preview").get("confirmation_id").asString();
        GEMINI.thenSays("Good to know.");
        say("by the way, I'm vegetarian");

        Answer pressed = press("confirm", Map.of("confirmation_id", card));
        assertThat(pressed.names()).doesNotContain("order");
        assertThat(pressed.text()).contains("which you ruled out in this chat");
    }

    @Test
    void aBusyAiForgetsNothingThatWasSaid() throws Exception {
        asha = TestUsers.bearer(mvc, "nonveg", "Bengaluru");
        press("add", Map.of("dish_id", DOSA));
        assertThat(say("I'm vegetarian, no peanuts").names()).as("no model has quota").contains("error");

        assertThat(press("add", Map.of("dish_id", LEMON_RICE_WITH_PEANUT)).names()).doesNotContain("cart");
        press("add", Map.of("dish_id", DOSA));
        say("and something to drink");
        assertThat(say("yes").names()).as("the last question wasn't about the order").doesNotContain("order");
    }

    @Test
    void theMemoryStartsWithWordsOfThePerson() throws Exception {
        GEMINI.thenSays("Hello.");
        say("hi");
        say("how are you");                                  // no quota, so this message has no answer
        for (int i = 0; i < 5; i++) {
            GEMINI.thenSays("Answer " + i + ".");
            say("question " + i);
        }
        assertThat(GEMINI.requests.getLast().at("/contents/0/role").asString()).isEqualTo("user");
    }

    @Test
    void aForgottenPreviewIsMadeByCode() throws Exception {
        GEMINI.thenCalls("add_to_cart", Map.of("dish_id", DOSA, "quantity", 2)).thenSays("Two dosas it is.");

        Answer answer = say("two mysore masala dosas");
        assertThat(answer.tools()).containsExactly("add_to_cart", "preview_order");
        assertThat(answer.text()).startsWith("Two dosas it is.").endsWith("Shall I place the order?");
    }

    @Test
    void theNextModelGoesOnWhereTheFirstOneStopped() throws Exception {
        GEMINI.thenCalls("add_to_cart", Map.of("dish_id", DOSA)).thenIsOutOfQuota().thenSays("One dosa is on your plate.");

        Answer answer = say("a mysore masala dosa");
        assertThat(GEMINI.models).containsExactly("one", "one", "two");
        assertThat(lastRequest()).contains("already done for this message").contains("add_to_cart");
        assertThat(answer.first("preview").get("total").asInt()).as("one dosa, not two").isEqualTo(343);
    }

    @Test
    void whenNoModelHasQuotaGenieSearchesForTheWordsItself() throws Exception {
        Answer answer = say("a mysore masala dosa under 300 please");

        assertThat(GEMINI.models).containsExactly("one", "two", "three");
        assertThat(answer.names()).containsExactly("start", "tool_start", "tool_end", "options", "done");
        assertThat(answer.first("tool_start").at("/args/query").asString()).isEqualTo("dosa masala mysore");
        assertThat(answer.first("tool_start").at("/args/max_price").asInt()).isEqualTo(300);
        assertThat(answer.text()).startsWith("My free AI answers are used up");
        assertThat(press("add", Map.of("dish_id", DOSA)).names()).as("buttons still work").contains("cart");
    }

    @Test
    void withoutAiAndWithoutAFoodWordGenieSaysThatSheIsBusy() throws Exception {
        assertThat(say("how was your day").first("error").get("code").asString()).isEqualTo("GENIE_BUSY");
    }

    @Test
    void aModelThatNeverStopsCallingToolsIsStopped() throws Exception {
        for (int i = 0; i < 20; i++) {
            GEMINI.thenCalls("view_cart", Map.of());
        }
        Answer answer = say("what is in my cart");

        assertThat(answer.tools()).hasSize(8);
        assertThat(answer.names()).contains("error");
    }

    @Test
    void makeItTwoWithNothingBeforeAsksOneQuestion() throws Exception {
        Answer answer = say("make it two");

        assertThat(answer.text()).containsOnlyOnce("?");
        assertThat(answer.tools()).isEmpty();
        assertThat(GEMINI.requests).isEmpty();
    }

    @Test
    void someoneElsesChatDoesNotExist() throws Exception {
        press("add", Map.of("dish_id", DOSA));
        asha = TestUsers.bearer(mvc, "veg", "Bengaluru");

        HttpResponse<String> answer = post(Map.of("conversation_id", chat, "message", "yes"));
        assertThat(answer.statusCode()).isEqualTo(404);
        assertThat(answer.body()).contains("CONVERSATION_NOT_FOUND");
    }

    @Test
    void brokenRequestsAreRefusedBeforeAnythingHappens() throws Exception {
        assertThat(post(Map.of()).body()).contains("INVALID_MESSAGE");
        assertThat(post(Map.of("message", " ")).body()).contains("INVALID_MESSAGE");
        assertThat(post(Map.of("message", "a".repeat(501))).statusCode()).isEqualTo(400);
        assertThat(post(Map.of("action", Map.of("type", "add"))).body()).contains("INVALID_MESSAGE");
        assertThat(post(Map.of("action", Map.of("type", "place_order"))).body()).contains("INVALID_REQUEST");
        asha = "Bearer tw_nobody";
        assertThat(post(Map.of("message", "hi")).statusCode()).isEqualTo(401);
    }
}
