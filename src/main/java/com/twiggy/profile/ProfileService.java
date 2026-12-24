package com.twiggy.profile;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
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

    /**
     * Loads the profile and locks its row until the transaction ends. Every change to a person's cart or orders starts
     * here, so two calls at the same moment run one after the other. MANDATORY: without a transaction the lock is useless.
     */
    @Transactional(propagation = Propagation.MANDATORY)
    public Profile lock(Long userId) {
        return profiles.findAndLockByUserId(userId).orElseThrow();
    }

    public void create(Long userId, ProfileInput input) {
        profiles.save(new Profile(userId, input));
    }

    @Transactional
    public void change(Long userId, ProfileInput input) {
        profiles.findAndLockByUserId(userId).orElseThrow().change(input);       // JPA writes the changes when the method ends
    }
}
