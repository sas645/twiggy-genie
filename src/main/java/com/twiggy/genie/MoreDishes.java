package com.twiggy.genie;

import com.twiggy.cart.CartLine;
import com.twiggy.cart.CartService;
import com.twiggy.catalog.CatalogService;
import com.twiggy.catalog.WordSearch;
import com.twiggy.genie.ChatRequest.Action;
import com.twiggy.genie.GenieTools.Answer;
import com.twiggy.profile.ProfileService;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.regex.Pattern;
import java.util.stream.Collectors;
import org.jspecify.annotations.Nullable;
import org.springframework.stereotype.Component;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;
import tools.jackson.databind.node.ObjectNode;

/** Looking around without the AI: a whole menu, more from the same kitchen, the last pictures again, a near miss. */
@Component
class MoreDishes {

    private static final int SUGGESTIONS = 4;
    private static final Pattern SHOWN = Pattern.compile("\\[shown as pictures: (.*)]");
    private static final Pattern DISH_ID = Pattern.compile("D\\d{4}");
    private static final JsonMapper JSON = JsonMapper.shared();

    private final CatalogService catalog;
    private final CartService carts;
    private final ProfileService profiles;
    private final WordSearch wordSearch;

    MoreDishes(CatalogService catalog, CartService carts, ProfileService profiles, WordSearch wordSearch) {
        this.catalog = catalog;
        this.carts = carts;
        this.profiles = profiles;
        this.wordSearch = wordSearch;
    }

    /** Everything one restaurant has for this person. Without an id: the restaurant of the cart. */
    void menu(Turn turn, @Nullable String restaurantId) {
        String id = restaurantId == null ? carts.view(turn.userId()).restaurantId() : restaurantId;
        if (id == null) {
            turn.say("Your plate is empty, so there is no restaurant yet. What would you like?",
                    "Plate khaali hai, toh abhi koi restaurant nahi hai. Kya khana hai?");
            return;
        }
        Answer menu = turn.tools().call("get_menu", Map.of("restaurant_id", id));
        if (menu.refused()) {
            turn.say(menu.message());
            return;
        }
        List<ObjectNode> dishes = turn.tools().fitting(menu.json());
        String name = menu.json().path("name").asString();
        if (!menu.json().path("is_open").asBoolean()) {
            turn.say("%s is closed right now, so you can look but not order.",
                    "%s abhi band hai: dekh sakte hain, order nahi kar sakte.", name);
        }
        if (dishes.isEmpty()) {
            turn.say("Nothing at %s fits your food rules.", "%s mein aapke food rules ke hisaab se kuch nahi hai.", name);
        } else {
            turn.say("%s has %d " + (dishes.size() == 1 ? "dish" : "dishes") + " you can eat.",
                    "%s mein %d dishes hain jo aap kha sakte hain.", name, dishes.size());
        }
        show(turn, turn.in("Menu of %s", "%s ka menu", name), dishes);
    }

    /** The cart belongs to one restaurant, so after a dish the next thing somebody wants is on the same menu. */
    void fromTheSameKitchen(Turn turn, Answer preview) {
        var cart = carts.view(turn.userId());
        JsonNode menu = JSON.valueToTree(catalog.menu(cart.restaurantId(), profiles.of(turn.userId())));
        Set<String> names = cart.items().stream().map(CartLine::name).map(MoreDishes::plainName).collect(Collectors.toSet());
        Integer limit = turn.chat().said().money();
        int left = limit == null ? Integer.MAX_VALUE : limit - preview.total();     // don't tempt above what was typed

        List<ObjectNode> picked = turn.tools().fitting(menu).stream()
                .filter(dish -> dish.path("price").asInt() <= left)
                .filter(dish -> names.add(plainName(dish.path("name").asString())))     // each dish once, not in all its sizes
                .limit(SUGGESTIONS).toList();
        show(turn, turn.in("More from %s", "%s se aur bhi", cart.restaurantName()), picked);
        turn.offer("Whole menu", "Poora menu", Action.menu(cart.restaurantId()));
    }

    /** A menu the AI opened to answer a question: then the person sees it too. */
    void menuTheAiOpened(Turn turn) {
        JsonNode menu = turn.tools().menu();
        if (menu != null) {
            show(turn, turn.in("Menu of %s", "%s ka menu", menu.path("name").asString()), turn.tools().fitting(menu));
        }
    }

    private static void show(Turn turn, String title, List<ObjectNode> dishes) {
        if (!dishes.isEmpty()) {
            turn.events().send("menu", Map.of("title", title, "dishes", dishes));
        }
    }

    /** "Go back to the options": the pictures from before, with today's prices and times. False when there are none. */
    boolean lastPicturesAgain(Turn turn, List<ChatMessage> history) {
        List<String> ids = new ArrayList<>();
        for (ChatMessage line : history.reversed()) {
            var shown = SHOWN.matcher(line.content());
            if (line.role() == ChatMessage.Role.assistant && shown.find()) {
                DISH_ID.matcher(shown.group(1)).results().forEach(id -> ids.add(id.group()));
                break;
            }
        }
        List<ObjectNode> dishes = ids.stream().flatMap(id -> turn.tools().restaurantOf(id).stream()
                .flatMap(restaurant -> turn.tools().fitting(JSON.valueToTree(catalog.menu(restaurant, profiles.of(turn.userId())))).stream())
                .filter(dish -> dish.path("dish_id").asString().equals(id))).toList();
        if (!dishes.isEmpty()) {
            turn.say("Here are the dishes from before.", "Yeh rahi pehle wali dishes.");
            turn.tools().showAgain(dishes);
            turn.events().send("options", dishes);
        }
        return !dishes.isEmpty();
    }

    /** A search that a button asks for. */
    void search(Turn turn, Map<String, Object> filters) {
        Answer found = turn.tools().call("search_restaurants", filters);
        if (found.refused()) {
            turn.say(found.message());
        } else if (turn.tools().dishes().isEmpty()) {
            turn.say("Nothing fits that either.", "Ismein bhi kuch nahi mila.");
            nearMisses(turn);
        } else {
            turn.say("Here is what fits.", "Yeh mila.");
            turn.events().send("options", turn.tools().dishes());
        }
    }

    /** The free AI answers are used up: search with the words of the message. False when it says nothing about food. */
    boolean searchByWords(Turn turn, String message) {
        Map<String, Object> filters = new HashMap<>(wordSearch.read(message));
        if (filters.isEmpty()) {
            return false;
        }
        if (turn.chat().said().money() != null) {
            filters.put("max_price", turn.chat().said().money());
        }
        Answer found = turn.tools().call("search_restaurants", filters);
        if (found.refused()) {
            return false;
        }
        boolean nothing = turn.tools().dishes().isEmpty();
        turn.say("My free AI answers are used up for the moment, so I searched for your words myself.",
                "Free AI answers abhi khatam ho gaye, isliye aapke shabdon se seedha search kiya.");
        if (nothing) {
            turn.say("Nothing fits.", "Kuch nahi mila.");
            nearMisses(turn);
        } else {
            turn.say("Tap Add on what you like.", "Jo pasand aaye, us par Add dabaiye.");
            turn.events().send("options", turn.tools().dishes());
        }
        return true;
    }

    /** Nothing found: a button for each limit that is in the way, with the value that would find something. */
    void nearMisses(Turn turn) {
        for (JsonNode closest : turn.tools().closest()) {
            String argument = closest.path("argument").asString();
            int value = closest.path("value").asInt();
            Map<String, Object> filters = new HashMap<>(turn.tools().lastSearch());
            filters.put(argument, value);
            turn.offer(switch (argument) {
                case "max_eta_minutes" -> turn.in("In %d min instead", "%d min mein chalega", value);
                case "max_price" -> turn.in("From %s instead", "%s se chalega", OrderQuestion.rupees(value));
                default -> value == 0 ? turn.in("Not spicy instead", "Bina teekha chalega") : turn.in("Less spicy instead", "Kam teekha chalega");
            }, Action.search(filters));
        }
    }

    /** "Masala Dosa (Large)" and "Masala Dosa" are the same dish to somebody who looks for something else. */
    private static String plainName(String dish) { return dish.replaceAll("\\s*\\(.*", ""); }
}
