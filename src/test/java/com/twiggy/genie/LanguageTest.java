package com.twiggy.genie;

import static org.assertj.core.api.Assertions.assertThat;

import com.twiggy.TestUsers;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.assertj.MvcTestResult;

/** The language a person picks on "My plate" changes Genie's words, and nothing else. */
class LanguageTest extends PlayedChat {

    @Test
    void englishIsTheDefault() throws Exception {
        assertThat(profile()).contains("\"language\":\"english\"");
        assertThat(press("add", Map.of("dish_id", DOSA)).text()).startsWith("It's on your plate.");

        GEMINI.thenSays("Something hot, or something light?");
        say("something nice");
        assertThat(lastRequest()).contains("Reply in the language of the user's last message").doesNotContain("{language}");
    }

    @Test
    void anOrderFromStartToEndInHinglish() throws Exception {
        choose("hinglish");
        Answer added = press("add", Map.of("dish_id", DOSA));
        assertThat(added.text()).startsWith("Plate mein aa gaya. ₹343, lagbhag ").endsWith("Order place kar doon?");
        assertThat(added.first("next").get(0).get("label").asString()).isEqualTo("Haan, order karo");

        assertThat(say("haan").text()).startsWith("Ho gaya, order place kar diya: ₹343");
        assertThat(GEMINI.requests).as("the fixed sentences need no AI").isEmpty();
    }

    @Test
    void theAiIsToldAndItsOwnQuestionIsNotAskedTwice() throws Exception {
        choose("hinglish");
        GEMINI.thenCalls("add_to_cart", Map.of("dish_id", DOSA)).thenCalls("preview_order", Map.of())
                .thenSays("Ek dosa ready hai. Order place kar doon?");

        assertThat(say("one mysore masala dosa please").text()).containsOnlyOnce("Order place kar doon?")
                .doesNotContain("Shall I place");
        assertThat(lastRequest()).contains("always reply in simple Hinglish");
    }

    @Test
    void theRulesStayTheSameInEveryLanguage() throws Exception {
        asha = TestUsers.bearer(mvc, "veg", "Bengaluru");
        choose("hinglish");

        assertThat(press("add", Map.of("dish_id", CHICKEN)).text()).contains("Chettinad Chicken").doesNotContain("Plate mein aa gaya");
        assertThat(mvc.get().uri("/api/cart").header("Authorization", asha)).bodyText().contains("\"items\":[]");
    }

    @Test
    void theChoiceCanChangeInTheMiddleOfAChat() throws Exception {
        choose("hinglish");
        assertThat(say("undo").text()).isEqualTo("Wapas karne ko kuch nahi hai.");
        choose("english");
        assertThat(say("undo").text()).isEqualTo("There is nothing to undo.");

        GEMINI.thenSays("Idli is light.");
        say("something light please");
        assertThat(lastRequest()).contains("Only the last message counts").doesNotContain("always reply in simple Hinglish");
    }

    @Test
    void changingTheFoodRulesKeepsTheLanguage() throws Exception {
        choose("hinglish");
        assertThat(put("/api/profile", "{\"diet\": \"jain\"}")).hasStatusOk();
        assertThat(profile()).contains("\"language\":\"hinglish\"", "\"diet\":\"jain\"");
    }

    @Test
    void anUnknownLanguageIsRefused() throws Exception {
        for (String body : new String[] {"{\"language\": \"klingon\"}", "{}"}) {
            assertThat(put("/api/profile/language", body)).hasStatus(400).bodyText().contains("INVALID_LANGUAGE");
        }
        assertThat(profile()).contains("\"language\":\"english\"");
    }

    private void choose(String language) {
        assertThat(put("/api/profile/language", "{\"language\": \"" + language + "\"}")).hasStatusOk();
    }

    private MvcTestResult put(String path, String body) {
        return mvc.put().uri(path).header("Authorization", asha).contentType(MediaType.APPLICATION_JSON).content(body).exchange();
    }

    private String profile() throws Exception {
        return mvc.get().uri("/api/profile").header("Authorization", asha).exchange().getResponse().getContentAsString();
    }
}
