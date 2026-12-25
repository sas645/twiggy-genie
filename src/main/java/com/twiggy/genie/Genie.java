package com.twiggy.genie;

import com.twiggy.account.AccountService;
import com.twiggy.cart.CartLine;
import com.twiggy.cart.CartService;
import com.twiggy.cart.CartView;
import com.twiggy.catalog.Catalog;
import com.twiggy.common.Refusal;
import com.twiggy.genie.Conversation.Stage;
import com.twiggy.genie.GenieTools.Answer;
import com.twiggy.profile.Profile;
import com.twiggy.profile.ProfileService;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.time.Clock;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.stream.Collectors;
import org.jspecify.annotations.Nullable;
import org.springframework.ai.chat.messages.AssistantMessage;
import org.springframework.ai.chat.messages.Message;
import org.springframework.ai.chat.messages.SystemMessage;
import org.springframework.ai.chat.messages.UserMessage;
import org.springframework.core.env.Environment;
import org.springframework.core.io.ClassPathResource;
import org.springframework.stereotype.Component;

/**
 * Answers one message. Buttons and a plain yes are handled by code; everything else goes to the AI. Only code can place an
 * order, and only when the order question was the last thing Genie said or the button of that card was pressed.
 */
@Component
class Genie {

    private static final ZoneId INDIA = ZoneId.of("Asia/Kolkata");

    /** Everything that belongs to the message we are answering. */
    private record Turn(Long userId, Conversation chat, GenieTools tools, ChatEvents events, Reply reply) {

        void say(String words) { reply.goOn(words); }
    }

    private final Gemini gemini;
    private final ConversationRepository conversations;
    private final ChatMessageRepository messages;
    private final AiQuota quota;
    private final AccountService accounts;
    private final ProfileService profiles;
    private final CartService carts;
    private final Catalog catalog;
    private final Environment env;
    private final Clock clock;
    private final String prompt;

    Genie(Gemini gemini, ConversationRepository conversations, ChatMessageRepository messages, AiQuota quota,
          AccountService accounts, ProfileService profiles, CartService carts, Catalog catalog, Environment env, Clock clock)
            throws IOException {
        this.gemini = gemini;
        this.conversations = conversations;
        this.messages = messages;
        this.quota = quota;
        this.accounts = accounts;
        this.profiles = profiles;
        this.carts = carts;
        this.catalog = catalog;
        this.env = env;
        this.clock = clock;
        this.prompt = new ClassPathResource("genie/system.txt").getContentAsString(StandardCharsets.UTF_8);
    }

    /** Answers a typed message or a button. Returns what the AI used, or Usage.NONE when it wasn't asked. */
    Gemini.Usage answer(Long userId, String token, Conversation chat, ChatRequest request, ChatEvents events) {
        boolean orderQuestionWasLast = chat.isQuestionOpen();
        List<ChatMessage> history = messages.findTop10ByConversationIdOrderByIdDesc(chat.id()).reversed();
        chat.closeQuestion();
        if (request.message() != null) {
            chat.remember(chat.said().plus(SaidLimits.in(request.message())));
        }
        conversations.save(chat);       // now already: if the AI is busy, what was said must still count
        save(chat, ChatMessage.Role.user, request.action() == null ? request.message() : describe(request.action()),
                Gemini.Usage.NONE);

        Reply reply = new Reply(events);
        Gemini.Usage used = Gemini.Usage.NONE;
        int port = env.getRequiredProperty("local.server.port", Integer.class);
        try (GenieTools tools = new GenieTools(port, token, catalog, chat.said(), events, reply)) {
            Turn turn = new Turn(userId, chat, tools, events, reply);
            if (request.action() != null) {
                press(turn, request.action());
            } else if (orderQuestionWasLast && ShortAnswer.in(request.message()) == ShortAnswer.YES) {
                saidYes(turn);
            } else if (chat.stage() != null && ShortAnswer.in(request.message()) == ShortAnswer.NO) {
                chat.forgetOrder();
                turn.say("Okay, nothing is ordered. Your cart stays as it is.");
            } else if (history.isEmpty() && ShortAnswer.pointsBack(request.message()) && carts.view(userId).items().isEmpty()) {
                turn.say("Your cart is empty, so what would you like: a dosa, a biryani, or something light?");
            } else {
                used = think(turn, history, request.message());
            }
            save(chat, ChatMessage.Role.assistant, reply + shownDishes(tools), used);
        }
        conversations.save(chat);
        return used;
    }

    // ---- buttons: no AI, so they are instant and use no quota ----

    private void press(Turn turn, ChatRequest.Action action) {
        switch (action.type()) {
            case add -> {
                int quantity = action.quantity() == null ? 1 : action.quantity();
                changeCart(turn, "add_to_cart", Map.of("dish_id", action.dishId(), "quantity", quantity));
            }
            case set_quantity ->
                    changeCart(turn, "update_cart_item", Map.of("dish_id", action.dishId(), "quantity", action.quantity()));
            case review -> showCard(turn);
            case confirm -> place(turn, action.confirmationId());
        }
    }

    private void changeCart(Turn turn, String tool, Map<String, Object> args) {
        Answer cart = turn.tools().call(tool, args);
        if (cart.refused()) {
            turn.say(cart.message());
        } else if (cart.json().path("items").isEmpty()) {
            turn.chat().forgetOrder();
            turn.say("Your plate is empty now.");
        } else {
            turn.say("It's on your plate.");
            preview(turn);
        }
    }

    private String describe(ChatRequest.Action action) {
        String dish = action.dishId() == null ? "" : catalog.dish(action.dishId()).map(found -> found.name() + " (" + found.id() + ")")
                .orElse(action.dishId());
        return switch (action.type()) {
            case add -> "[pressed Add on " + dish + "]";
            case set_quantity -> "[changed " + dish + " to " + action.quantity() + "]";
            case review -> "[pressed Check the order]";
            case confirm -> "[pressed Place order]";
        };
    }

    // ---- the order question ----

    private void preview(Turn turn) {
        Answer preview = turn.tools().call("preview_order", Map.of());
        if (preview.refused()) {
            turn.chat().forgetOrder();
            turn.say(preview.message());
        } else {
            ask(turn, preview);
        }
    }

    /** Shows the card and asks for the yes, or first asks about a total above the amount typed in the chat. */
    private void ask(Turn turn, Answer preview) {
        String id = preview.json().path("confirmation_id").asString();
        Integer limit = turn.chat().said().money();
        turn.tools().hidePreview();
        if (turn.chat().said().isAboveMoney(preview.total())) {
            turn.chat().askAboutMoney(id);
            turn.say("That's %s, above the %s you asked for. Keep it, or shall I find something cheaper?"
                    .formatted(rupees(preview.total()), rupees(limit)));
            return;
        }
        turn.events().send("preview", preview.json());
        turn.chat().askForYes(id);
        if (!turn.reply().asksForTheYes()) {
            turn.say("%s, with you in about %d min. Shall I place the order?".formatted(rupees(preview.total()), preview.minutes()));
        }
    }

    private void saidYes(Turn turn) {
        if (turn.chat().stage() == Stage.OVER_LIMIT) {
            showCard(turn);
        } else {
            place(turn, turn.chat().confirmationId());
        }
    }

    /** "Keep it", said to the money question, only shows the card; the order still needs its own yes. */
    private void showCard(Turn turn) {
        if (turn.chat().stage() == Stage.OVER_LIMIT) {
            turn.chat().forgetSpendingLimit();
        }
        preview(turn);
    }

    private void place(Turn turn, String confirmationId) {
        Conversation chat = turn.chat();
        Refusal ruledOut = ruledOutInCart(turn);        // said after the card was shown
        if (ruledOut != null) {
            chat.forgetOrder();
            turn.say(ruledOut.getMessage());
            return;
        }
        boolean second = chat.stage() == Stage.AWAITING_SECOND_YES && confirmationId.equals(chat.confirmationId());
        Answer order = turn.tools().call("place_order", second
                ? Map.of("confirmation_id", confirmationId, "reconfirmation_token", chat.reconfirmationToken())
                : Map.of("confirmation_id", confirmationId));
        Details details = new Details(order);

        switch (order.code()) {
            case "OK" -> {
                chat.forgetOrder();
                turn.say("Done, your order is placed: %s, with you in about %d min.".formatted(rupees(order.total()), order.minutes()));
            }
            case "RECONFIRMATION_REQUIRED" -> {
                int total = details.number("total");
                chat.askForSecondYes(confirmationId, details.text("reconfirmation_token"));
                turn.events().send("second_yes", Map.of("confirmation_id", confirmationId, "total", total));
                turn.say("That's %s. Anything above ₹2,000 needs a second yes from you. Still good?".formatted(rupees(total)));
            }
            case "CART_CHANGED", "CONFIRMATION_EXPIRED", "RECONFIRMATION_INVALID" -> {
                turn.say(order.code().equals("CONFIRMATION_EXPIRED") ? "That card is older than 5 minutes, so here is a fresh one."
                        : "Something changed since that card, so here is a new one.");
                preview(turn);
            }
            case "CONFIRMATION_USED" -> {       // a second click, or a retry after a lost answer
                chat.forgetOrder();
                Answer placed = turn.tools().call("track_order", Map.of("order_id", details.text("order_id")));
                if (!placed.refused()) {
                    turn.events().send("order", placed.json());
                }
                turn.say("That order is already placed, so I didn't order it twice.");
            }
            default -> {
                chat.forgetOrder();
                turn.say(order.message());
            }
        }
    }

    private @Nullable Refusal ruledOutInCart(Turn turn) {
        return turn.tools().ruledOut(carts.view(turn.userId()).items().stream().map(CartLine::dishId).toList());
    }

    private record Details(Answer refusal) {
        String text(String field) { return refusal.json().path("details").path(field).asString(""); }

        int number(String field) { return refusal.json().path("details").path(field).asInt(); }
    }

    // ---- everything else: the AI ----

    private Gemini.Usage think(Turn turn, List<ChatMessage> history, String message) {
        quota.check(turn.userId());
        List<Message> talk = new ArrayList<>();
        talk.add(new SystemMessage(systemPrompt(turn)));
        // Gemini wants a person's words first, but the last ten messages may begin with an answer
        for (ChatMessage line : history.stream().dropWhile(line -> line.role() == ChatMessage.Role.assistant).toList()) {
            talk.add(line.role() == ChatMessage.Role.user ? new UserMessage(line.content()) : new AssistantMessage(line.content()));
        }
        Gemini.Usage used = gemini.answer(talk, message, turn.tools(), turn.reply());

        GenieTools tools = turn.tools();
        if (tools.preview() != null) {
            ask(turn, tools.preview());
        } else if (tools.cartChanged()) {
            changedWithoutPreview(turn);
        } else {
            sideQuestion(turn);
        }
        return used;
    }

    /** The model changed the cart but forgot the preview, so code makes it: a cart change always ends in a card. */
    private void changedWithoutPreview(Turn turn) {
        if (carts.view(turn.userId()).items().isEmpty()) {
            turn.chat().forgetOrder();
        } else {
            preview(turn);
        }
    }

    private void sideQuestion(Turn turn) {
        if (!turn.tools().dishes().isEmpty()) {
            turn.events().send("options", turn.tools().dishes());
        }
        if (turn.reply().isEmpty()) {
            turn.say(turn.tools().dishes().isEmpty() ? "I didn't get that. What would you like to eat?" : "Here is what I found.");
        }
        Conversation chat = turn.chat();
        if (chat.stage() == Stage.OVER_LIMIT || ruledOutInCart(turn) != null) {
            chat.forgetOrder();
        } else if (chat.stage() != null && !turn.reply().endsWithAQuestion()) {
            turn.reply().breakLine();
            turn.reply().add("Your cart is still ready: %s. Shall I place the order?"
                    .formatted(rupees(carts.view(turn.userId()).total())));
            chat.reopenQuestion();
        }
    }

    private String systemPrompt(Turn turn) {
        Profile profile = profiles.of(turn.userId());
        Map<String, Object> facts = Map.of(
                "{name}", accounts.nameOf(turn.userId()),
                "{city}", profile.city(),
                "{diet}", profile.diet(),
                "{allergens}", profile.allergens().isEmpty() ? "none" : profile.allergens(),
                "{budget}", profile.budget(),
                "{said}", turn.chat().said().asText(),
                "{cart}", describe(carts.view(turn.userId())),
                "{meal}", mealTime());
        String text = prompt;
        for (var fact : facts.entrySet()) {
            text = text.replace(fact.getKey(), fact.getValue().toString());
        }
        return text;
    }

    private static String describe(CartView cart) {
        if (cart.items().isEmpty()) {
            return "empty";
        }
        return cart.items().stream().map(line -> line.quantity() + " x " + line.name() + " (" + line.dishId() + ")")
                .collect(Collectors.joining(", ")) + " from " + cart.restaurantName() + " (" + cart.restaurantId() + "), total ₹"
                + cart.total();
    }

    private String mealTime() {
        int hour = clock.instant().atZone(INDIA).getHour();
        return hour < 5 ? "late night" : hour < 11 ? "breakfast time" : hour < 16 ? "lunch time" : hour < 19 ? "snack time"
                : hour < 23 ? "dinner time" : "late night";
    }

    /** The pictures aren't words, so the memory of the chat gets them as a note: "the second one" must mean something. */
    private static String shownDishes(GenieTools tools) {
        if (tools.dishes().isEmpty() || tools.cartChanged()) {
            return "";
        }
        return tools.dishes().stream().map(dish -> dish.path("dish_id").asString() + " " + dish.path("name").asString() + " ₹"
                        + dish.path("price").asInt() + " from " + dish.path("restaurant_name").asString())
                .collect(Collectors.joining("; ", "\n[shown as pictures: ", "]"));
    }

    private void save(Conversation chat, ChatMessage.Role role, String content, Gemini.Usage used) {
        messages.save(new ChatMessage(chat.id(), role, content, used, clock.instant()));
    }

    private static String rupees(int amount) { return "₹" + String.format(Locale.ENGLISH, "%,d", amount); }
}
