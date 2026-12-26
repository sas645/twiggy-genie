package com.twiggy.genie;

import com.twiggy.catalog.Catalog;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.springframework.stereotype.Component;
import tools.jackson.databind.PropertyNamingStrategies;
import tools.jackson.databind.annotation.JsonNaming;

/**
 * Makes saved lines readable for a person. The database also keeps notes that are only for the AI: "[pressed Undo]" for a button,
 * and which dishes were shown.
 */
@Component
class PastChat {

    /** Title: the first thing that was said. Order ids: what was ordered in this chat, empty for a chat without an order. */
    @JsonNaming(PropertyNamingStrategies.SnakeCaseStrategy.class)
    record Summary(Long conversationId, String title, String lastWords, Instant lastAt, List<String> orderIds) {}

    /** Dishes: what was shown as pictures, or the plan for a group, one short text for each dish. */
    record Line(ChatMessage.Role role, String text, List<String> dishes) {}

    private static final Pattern NOTE = Pattern.compile("\\n\\[(shown as pictures|plan): ([^\\n]*)]");
    private static final Pattern BUTTON = Pattern.compile("\\[(?:pressed )?(.+)]");
    private static final Pattern RESTAURANT_ID = Pattern.compile("R\\d{3}");

    private final Catalog catalog;

    PastChat(Catalog catalog) {
        this.catalog = catalog;
    }

    Summary summary(ChatEnds chat, List<String> orderIds) {
        return new Summary(chat.first().conversationId(), line(chat.first()).text(), line(chat.last()).text(), chat.last().createdAt(),
                orderIds);
    }

    Line line(ChatMessage saved) {
        if (saved.role() == ChatMessage.Role.user) {
            return new Line(saved.role(), said(saved.content()), List.of());
        }
        List<String> dishes = new ArrayList<>();
        Matcher note = NOTE.matcher(saved.content());
        while (note.find()) {
            boolean isPlan = note.group(1).equals("plan");
            for (String dish : note.group(2).split(isPlan ? ", " : "; ")) {
                dishes.add(isPlan ? planned(dish) : dish.replaceFirst("^D\\d{4} ", ""));
            }
        }
        return new Line(saved.role(), note.replaceAll("").strip(), dishes);
    }

    /** "[pressed Add on Masala Dosa (D0001)]" becomes "Add Masala Dosa". What was typed stays as it is. */
    private String said(String content) {
        Matcher button = BUTTON.matcher(content);
        if (!button.matches()) {
            return content;
        }
        String text = button.group(1).replaceFirst("searched again with .*", "searched again").replace("Add on ", "Add ")
                .replaceAll(" \\(D\\d{4}\\)", "");
        text = RESTAURANT_ID.matcher(text).replaceAll(id -> Matcher.quoteReplacement(
                catalog.restaurant(id.group()).map(found -> found.name()).orElse(id.group())));
        return Character.toUpperCase(text.charAt(0)) + text.substring(1);
    }

    /** "D0001 x2" becomes "2 × Mysore Masala Dosa". */
    private String planned(String dish) {
        String[] parts = dish.split(" x");
        return parts[1] + " × " + catalog.dish(parts[0]).map(found -> found.name()).orElse(parts[0]);
    }
}
