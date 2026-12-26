package com.twiggy.account;

import com.twiggy.profile.Profile;
import com.twiggy.profile.ProfileView;
import java.time.LocalDate;
import java.time.ZoneId;

/** The signed-in person as the website sees them. */
record AccountView(String name, String email, User.Kind kind, LocalDate joined, Language language, ProfileView profile) {

    private static final ZoneId INDIA = ZoneId.of("Asia/Kolkata");

    static AccountView of(User user, Profile profile) {
        LocalDate joined = LocalDate.ofInstant(user.createdAt(), INDIA);
        return new AccountView(user.name(), user.email(), user.kind(), joined, user.language(), ProfileView.of(profile));
    }
}
