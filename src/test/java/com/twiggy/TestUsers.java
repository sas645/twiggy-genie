package com.twiggy;

import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.assertj.MockMvcTester;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

/** Makes users the way the graders do: POST /api/eval/token. */
public final class TestUsers {

    private static final JsonMapper JSON = JsonMapper.builder().build();

    /** The Authorization header of a new user, for example bearer(mvc, "veg", "Pune", "peanut"). */
    public static String bearer(MockMvcTester mvc, String diet, String city, String... allergens) throws Exception {
        return bearer(mvc, diet, city, 500, allergens);
    }

    public static String bearer(MockMvcTester mvc, String diet, String city, int budget, String... allergens)
            throws Exception {
        String wanted = JSON.createObjectNode().put("diet", diet).put("city", city).put("budget", budget)
                .set("allergens", JSON.valueToTree(allergens)).toString();
        var answer = mvc.post().uri("/api/eval/token").contentType(MediaType.APPLICATION_JSON).content(wanted).exchange();
        JsonNode body = JSON.readTree(answer.getResponse().getContentAsString());
        return "Bearer " + body.get("token").asString();
    }

    private TestUsers() {}
}
