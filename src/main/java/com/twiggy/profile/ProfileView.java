package com.twiggy.profile;

import com.twiggy.common.Allergen;
import com.twiggy.common.City;
import java.util.List;
import tools.jackson.databind.PropertyNamingStrategies;
import tools.jackson.databind.annotation.JsonNaming;

/** The profile as the website and the AI assistants see it. */
@JsonNaming(PropertyNamingStrategies.SnakeCaseStrategy.class)
public record ProfileView(Diet diet, List<Allergen> allergens, List<String> unverifiedAllergens, City city, int budget,
                          String deliveryAddress) {

    public static ProfileView of(Profile profile) {
        return new ProfileView(profile.diet(), List.copyOf(profile.allergens()), List.copyOf(profile.unverifiedAllergens()),
                profile.city(), profile.budget(), profile.address());
    }
}
