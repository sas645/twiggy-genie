package com.twiggy.genie;

import com.twiggy.common.Allergen;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.Arrays;
import java.util.TreeSet;
import java.util.stream.Collectors;

/** One chat. It remembers which question is waiting for a yes, so a restart of the server forgets nothing. */
@Entity
@Table(name = "conversations")
class Conversation {

    /** OVER_LIMIT: "that's more than you said, keep it?" The other two are the first and the second yes to an order. */
    enum Stage { OVER_LIMIT, AWAITING_YES, AWAITING_SECOND_YES }

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    private Long userId;
    private String pendingConfirmationId;
    @Enumerated(EnumType.STRING)
    private Stage pendingStage;
    private String pendingReconfirmationToken;
    private boolean questionOpen;
    private Integer spendingLimit;
    private String saidDiet;
    private String saidAllergens;
    private Instant createdAt;

    /** Only for JPA, which builds an empty object and then fills the fields. */
    protected Conversation() {}

    Conversation(Long userId, Instant now) {
        this.userId = userId;
        this.createdAt = now;
    }

    void askForYes(String confirmationId) { ask(Stage.AWAITING_YES, confirmationId, null); }

    void askForSecondYes(String confirmationId, String token) { ask(Stage.AWAITING_SECOND_YES, confirmationId, token); }

    void askAboutMoney(String confirmationId) { ask(Stage.OVER_LIMIT, confirmationId, null); }

    private void ask(Stage stage, String confirmationId, String token) {
        pendingStage = stage;
        pendingConfirmationId = confirmationId;
        pendingReconfirmationToken = token;
        questionOpen = true;
    }

    /** The order question isn't the last thing Genie said any more, so a yes would answer something else. */
    void closeQuestion() { questionOpen = false; }

    void reopenQuestion() { questionOpen = true; }

    void forgetOrder() {
        pendingStage = null;
        pendingConfirmationId = null;
        pendingReconfirmationToken = null;
        questionOpen = false;
    }

    SaidLimits said() {
        var allergens = new TreeSet<Allergen>();
        if (saidAllergens != null) {
            Arrays.stream(saidAllergens.split(",")).map(Allergen::valueOf).forEach(allergens::add);
        }
        return new SaidLimits(spendingLimit, saidDiet, allergens);
    }

    void remember(SaidLimits said) {
        spendingLimit = said.money();
        saidDiet = said.diet();
        saidAllergens = said.allergens().isEmpty() ? null
                : said.allergens().stream().map(Allergen::name).collect(Collectors.joining(","));
    }

    void forgetSpendingLimit() { spendingLimit = null; }

    Long id() { return id; }

    Stage stage() { return pendingStage; }

    String confirmationId() { return pendingConfirmationId; }

    String reconfirmationToken() { return pendingReconfirmationToken; }

    boolean isQuestionOpen() { return questionOpen; }
}
