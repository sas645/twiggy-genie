package com.twiggy.profile;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Loads and changes profiles. Everything that checks a dish asks here first. */
@Service
public class ProfileService {

    private final ProfileRepository profiles;

    ProfileService(ProfileRepository profiles) {
        this.profiles = profiles;
    }

    public Profile of(Long userId) {
        return profiles.findById(userId).orElseThrow();
    }

    public void create(Long userId, ProfileInput input) {
        profiles.save(new Profile(userId, input));
    }

    @Transactional
    public void change(Long userId, ProfileInput input) {
        of(userId).change(input);       // JPA writes the changes when the method ends
    }
}
