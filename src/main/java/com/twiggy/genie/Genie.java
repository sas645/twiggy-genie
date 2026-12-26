package com.twiggy.genie;

import com.twiggy.account.AccountService;
import com.twiggy.account.Language;
import com.twiggy.cart.CartService;
import com.twiggy.cart.CartView;
import com.twiggy.catalog.Catalog;
import com.twiggy.common.Refusal;
import com.twiggy.genie.Conversation.Stage;
import com.twiggy.group.GroupService;
import com.twiggy.order.OrderService;
import com.twiggy.order.OrderStatus;
import com.twiggy.order.OrderView;
import com.twiggy.profile.Profile;
import com.twiggy.profile.ProfileService;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.time.Clock;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;
import org.springframework.ai.chat.messages.AssistantMessage;
import org.springframework.ai.chat.messages.Message;
import org.springframework.ai.chat.messages.SystemMessage;
import org.springframework.ai.chat.messages.UserMessage;
import org.springframework.core.env.Environment;
import org.springframework.core.io.ClassPathResource;
import org.springframework.stereotype.Component;
import tools.jackson.databind.JsonNode;

/**
 * Answers one message. Buttons, commands and a plain yes are handled by code; everything else goes to the AI. Only code can
 * place an order, and only when the order question was the last thing Genie said or the button of that card was pressed.
 */
@Component
class Genie {

    private static final ZoneId INDIA = ZoneId.of("Asia/Kolkata");

    private final Gemini gemini;
    private final ConversationRepository conversations;
    private final ChatMessageRepository messages;
    private final AiQuota quota;
    private final AccountService accounts;
    private final ProfileService profiles;
    private final CartService carts;
    private final OrderService orders;
    private final OrderQuestion question;
    private final CartMoves cartMoves;
    private final MoreDishes moreDishes;
    private final AfterOrder afterOrder;
    private final GroupService groups;
    private final Catalog catalog;
    private final Environment env;
    private final Clock clock;
    private static final String FOLLOW_THE_PERSON = """
            Reply in the language of the user's last message: English gets plain English without Hindi words, Hinglish gets Hinglish.
              A Hindi dish name in an English message doesn't make it Hinglish. Only the last message counts: answer an English
              message in English even when all earlier answers in this chat are in Hinglish.""";
    private static final String HINGLISH = """
            The user chose Hinglish: always reply in simple Hinglish, also when they write English. Hinglish is everyday Hindi in
              Latin letters with common English words. Say "aap". Keep dish, restaurant and allergen names exactly as the tools give
              them. After preview_order, and only then, ask "Order place kar doon?" instead of "Shall I place the order?".""";
    private final String prompt;

    Genie(Gemini gemini, ConversationRepository conversations, ChatMessageRepository messages, AiQuota quota,
          AccountService accounts, ProfileService profiles, CartService carts, OrderService orders, OrderQuestion question,
          CartMoves cartMoves, MoreDishes moreDishes, AfterOrder afterOrder, GroupService groups, Catalog catalog, Environment env,
          Clock clock)
            throws IOException {
        this.gemini = gemini;
        this.conversations = conversations;
        this.messages = messages;
        this.quota = quota;
        this.accounts = accounts;
        this.profiles = profiles;
        this.carts = carts;
        this.orders = orders;
        this.question = question;
        this.cartMoves = cartMoves;
        this.moreDishes = moreDishes;
        this.afterOrder = afterOrder;
        this.groups = groups;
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
            if (SaidLimits.dropsMoney(request.message())) {
                chat.forgetSpendingLimit();
            }
        }
        conversations.save(chat);       // now already: if the AI is busy, what was said must still count
        messages.save(new ChatMessage(chat.id(), ChatMessage.Role.user,
                request.action() == null ? request.message() : describe(request.action()), Gemini.Usage.NONE, clock.instant()));

        Reply reply = new Reply(events);
        Language language = accounts.languageOf(userId);
        Gemini.Usage used;
        Map<String, Integer> cartBefore = cartMoves.contents(userId);
        Map<String, Integer> friendsBefore = groups.fromFriends(userId);
        int port = env.getRequiredProperty("local.server.port", Integer.class);
        try (GenieTools tools = new GenieTools(port, token, catalog, chat.said(), language, events, reply)) {
            Turn turn = new Turn(userId, language, chat, tools, events, reply, new ArrayList<>());
            if (request.action() != null) {
                press(turn, request.action());
                used = Gemini.Usage.NONE;
            } else {
                used = read(turn, history, request.message(), orderQuestionWasLast);
            }
            if (!cartBefore.equals(cartMoves.contents(userId))) {
                conversations.forgetUndoInOtherChats(userId, chat.id());
                if (tools.cartChanged()) {
                    chat.rememberCart(cartBefore);
                }
            }
            if (!friendsBefore.equals(groups.fromFriends(userId))) {     // a friend was quicker than this answer
                chat.forgetCart();      // "undo" would throw the friend's dish away
            }
            turn.showNextSteps();
            ChatMessage answer = new ChatMessage(chat.id(), ChatMessage.Role.assistant, reply + shownDishes(tools) + shownPlan(tools), used,
                    clock.instant());
            if (tools.placedOrder() != null) {
                answer.placed(tools.placedOrder());
            }
            messages.save(answer);
        }
        conversations.save(chat);
        return used;
    }

    /** What has one clear meaning is done by code. The order matters: an open question comes before every command. */
    private Gemini.Usage read(Turn turn, List<ChatMessage> history, String message, boolean orderQuestionWasLast) {
        ShortAnswer shortAnswer = ShortAnswer.in(message);
        Command command = Command.in(message);
        boolean cardIsOpen = turn.chat().stage() != null;
        Map<String, Integer> plan = CartMoves.planIn(history.isEmpty() ? null : history.getLast());

        if (orderQuestionWasLast && shortAnswer == ShortAnswer.YES) {
            question.yes(turn);
        } else if (!plan.isEmpty() && shortAnswer == ShortAnswer.YES) {
            cartMoves.putOnPlate(turn, plan);
        } else if (cardIsOpen && (shortAnswer == ShortAnswer.NO || command == Command.CANCEL_ORDER)) {
            question.no(turn);      // "cancel the order" means the card they are looking at, never an older order
        } else if (command != Command.NONE) {
            obey(turn, command, history);
        } else if (history.isEmpty() && ShortAnswer.pointsBack(message) && carts.view(turn.userId()).items().isEmpty()) {
            turn.say("Your cart is empty, so what would you like: a dosa, a biryani, or something light?",
                    "Cart khaali hai, toh kya khana hai: dosa, biryani, ya kuch halka?");
        } else {
            return think(turn, history, message);
        }
        return Gemini.Usage.NONE;
    }

    private void obey(Turn turn, Command command, List<ChatMessage> history) {
        switch (command) {
            case BACK -> {
                if (turn.chat().stage() != null) {
                    question.no(turn);
                }
                if (!moreDishes.lastPicturesAgain(turn, history) && turn.reply().isEmpty()) {
                    turn.say("Okay. What would you like?", "Theek hai. Kya khana hai?");
                }
            }
            case SHOW_AGAIN -> {
                if (!moreDishes.lastPicturesAgain(turn, history)) {
                    turn.say("I haven't shown you any dishes that still fit. What would you like?",
                            "Pehle dikhayi koi dish ab fit nahi hoti. Kya khana hai?");
                }
            }
            case UNDO -> cartMoves.undo(turn);
            case EMPTY -> cartMoves.empty(turn);
            case REORDER -> cartMoves.orderAgain(turn, null);
            case TRACK -> afterOrder.track(turn);
            case CANCEL_ORDER -> afterOrder.cancel(turn);
            case NONE -> throw new IllegalArgumentException("Not a command");
        }
    }

    // ---- buttons: no AI, so they are instant and use no quota ----

    private void press(Turn turn, ChatRequest.Action action) {
        int quantity = action.quantity() == null ? 1 : action.quantity();
        switch (action.type()) {
            case add -> cartMoves.changeOne(turn, "add_to_cart", Map.of("dish_id", action.dishId(), "quantity", quantity));
            case set_quantity ->
                    cartMoves.changeOne(turn, "update_cart_item", Map.of("dish_id", action.dishId(), "quantity", quantity));
            case review -> question.showCard(turn);
            case confirm -> question.place(turn, action.confirmationId());
            case menu -> moreDishes.menu(turn, action.restaurantId());
            case search -> moreDishes.search(turn, action.filters());
            case start_fresh -> cartMoves.startFresh(turn, action.dishId(), quantity);
            case put_on_plate -> cartMoves.putOnPlate(turn, action.items().stream().collect(
                    Collectors.toMap(ChatRequest.Item::dishId, ChatRequest.Item::quantity, Integer::sum, LinkedHashMap::new)));
            case reorder -> cartMoves.orderAgain(turn, action.orderId());
            case empty -> cartMoves.empty(turn);
            case undo -> cartMoves.undo(turn);
            case track -> afterOrder.track(turn);
            case cancel_order -> afterOrder.cancel(turn);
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
            case menu -> "[opened the menu of " + (action.restaurantId() == null ? "the restaurant" : action.restaurantId()) + "]";
            case search -> "[searched again with " + action.filters() + "]";
            case start_fresh -> "[emptied the plate and pressed Add on " + dish + "]";
            case put_on_plate -> "[pressed Put it on my plate]";
            case reorder -> "[pressed Order the same again]";
            case empty -> "[emptied the plate]";
            case undo -> "[pressed Undo]";
            case track -> "[pressed Where is my food?]";
            case cancel_order -> "[pressed Cancel the order]";
        };
    }

    // ---- everything else: the AI ----

    private Gemini.Usage think(Turn turn, List<ChatMessage> history, String message) {
        warnAboutUncheckedAllergies(turn, message);
        Gemini.Usage used = Gemini.Usage.NONE;
        try {
            used = askTheAi(turn, history, message);
        } catch (Refusal busy) {
            if (turn.tools().cartChanged()) {       // it stopped half way: the person has to see what is on the plate
                turn.say("I had to stop half way, so have a look before you say yes.",
                        "Beech mein rukna pada, isliye haan bolne se pehle ek baar dekh lijiye.");
            } else if (moreDishes.searchByWords(turn, message)) {
                return used;
            } else {
                throw busy;
            }
        }

        GenieTools tools = turn.tools();
        if (tools.preview() != null) {
            question.ask(turn, tools.preview());
        } else if (tools.cartChanged()) {
            changedWithoutPreview(turn);
        } else {
            sideQuestion(turn);
        }
        return used;
    }

    private Gemini.Usage askTheAi(Turn turn, List<ChatMessage> history, String message) {
        quota.check(turn.userId());
        List<Message> talk = new ArrayList<>();
        talk.add(new SystemMessage(systemPrompt(turn)));
        // Gemini wants a person's words first, but the last ten messages may begin with an answer
        for (ChatMessage line : history.stream().dropWhile(line -> line.role() == ChatMessage.Role.assistant).toList()) {
            talk.add(line.role() == ChatMessage.Role.user ? new UserMessage(line.content()) : new AssistantMessage(line.content()));
        }
        return gemini.answer(talk, message, turn.tools(), turn.reply());
    }

    /** Silence would sound like "it's safe", so code says this, and not the AI, which might forget it. */
    private static void warnAboutUncheckedAllergies(Turn turn, String message) {
        List<String> unchecked = SaidLimits.uncheckedAllergies(message);
        if (!unchecked.isEmpty()) {
            turn.say("I can't check dishes for %s: restaurants only tell us about milk, egg, wheat, peanut, tree nuts, soy and shellfish. "
                            + "Please ask the restaurant before you eat.",
                    "%s ke liye dishes check nahi ho sakti: restaurants sirf milk, egg, wheat, peanut, tree nuts, soy aur shellfish ke "
                            + "baare mein batate hain. Khane se pehle restaurant se zaroor poochhiye.",
                    String.join(turn.in(" or ", " ya "), unchecked));
            turn.reply().keep();
        }
    }

    /** The model changed the cart but forgot the preview, so code makes it: a cart change always ends in a card. */
    private void changedWithoutPreview(Turn turn) {
        if (carts.view(turn.userId()).items().isEmpty()) {
            turn.chat().forgetOrder();
            turn.offer("Undo", "Wapas karo", ChatRequest.Action.of(ChatRequest.ActionType.undo));
        } else {
            question.preview(turn);
        }
    }

    private void sideQuestion(Turn turn) {
        GenieTools tools = turn.tools();
        if (tools.plan() != null) {
            showPlan(turn, tools.plan());
        } else if (!tools.dishes().isEmpty()) {
            turn.events().send("options", tools.dishes());
        } else {
            moreDishes.menuTheAiOpened(turn);
            moreDishes.nearMisses(turn);
        }
        if (turn.reply().isEmpty()) {
            if (tools.dishes().isEmpty() && tools.plan() == null) {
                turn.say("I didn't get that. What would you like to eat?", "Yeh samajh nahi aaya. Kya khana hai?");
            } else {
                turn.say("Here is what I found.", "Yeh mila.");
            }
        }
        if (tools.otherKitchen() != null) {
            cartMoves.offerToStartFresh(turn);
        }
        Conversation chat = turn.chat();
        if (chat.stage() == Stage.OVER_LIMIT || question.ruledOutInCart(turn) != null) {
            chat.forgetOrder();
            question.offerToTakeOff(turn);
        } else if (chat.stage() != null && tools.plan() == null && !turn.reply().endsWithAQuestion()) {
            turn.reply().breakLine();
            turn.reply().add(turn.in("Your cart is still ready: %s.", "Aapka cart abhi bhi ready hai: %s.",
                    OrderQuestion.rupees(carts.view(turn.userId()).total())) + " " + OrderQuestion.inWords(turn.language()));
            chat.reopenQuestion();
        }
    }

    private static void showPlan(Turn turn, JsonNode plan) {
        turn.events().send("plan", plan);
        List<ChatRequest.Item> items = plan.path("dishes").valueStream()
                .map(dish -> new ChatRequest.Item(dish.path("dish_id").asString(), dish.path("quantity").asInt())).toList();
        turn.offer("Put it on my plate", "Meri plate mein daalo", new ChatRequest.Action(ChatRequest.ActionType.put_on_plate, null, null, null, null, items, null,
                null));
    }

    private String systemPrompt(Turn turn) {
        Profile profile = profiles.of(turn.userId());
        List<OrderView> past = orders.list(turn.userId());
        Map<String, Object> facts = Map.ofEntries(
                Map.entry("{name}", accounts.nameOf(turn.userId())),
                Map.entry("{city}", profile.city()),
                Map.entry("{diet}", profile.diet()),
                Map.entry("{allergens}", profile.allergens().isEmpty() ? "none" : profile.allergens()),
                Map.entry("{budget}", profile.budget()),
                Map.entry("{said}", turn.chat().said().asText()),
                Map.entry("{cart}", describe(carts.view(turn.userId()))),
                Map.entry("{order}", latest(past)),
                Map.entry("{usual}", usual(past)),
                Map.entry("{meal}", mealTime()),
                Map.entry("{language}", turn.language().pick(FOLLOW_THE_PERSON, HINGLISH)));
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

    private static String latest(List<OrderView> past) {
        return past.isEmpty() ? "none yet" : past.getFirst().orderId() + " from " + past.getFirst().restaurantName() + ", "
                + past.getFirst().status();
    }

    /** The memory across chats: up to three dishes this person ordered most often. */
    private static String usual(List<OrderView> past) {
        Map<String, Long> times = past.stream().filter(order -> order.status() != OrderStatus.CANCELLED)
                .flatMap(order -> order.items().stream())
                .collect(Collectors.groupingBy(line -> line.name() + " (" + line.dishId() + ")", LinkedHashMap::new, Collectors.counting()));
        return times.isEmpty() ? "nothing yet" : times.entrySet().stream()
                .sorted(Map.Entry.<String, Long>comparingByValue().reversed()).limit(3).map(Map.Entry::getKey)
                .collect(Collectors.joining(", "));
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

    /** CartMoves.planIn reads this again when the next message is a yes. */
    private static String shownPlan(GenieTools tools) {
        if (tools.plan() == null || tools.cartChanged()) {
            return "";
        }
        return tools.plan().path("dishes").valueStream()
                .map(dish -> dish.path("dish_id").asString() + " x" + dish.path("quantity").asInt())
                .collect(Collectors.joining(", ", "\n[plan: ", "]"));
    }
}
