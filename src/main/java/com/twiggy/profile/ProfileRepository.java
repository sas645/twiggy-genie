package com.twiggy.profile;

import jakarta.persistence.LockModeType;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;

interface ProfileRepository extends JpaRepository<Profile, Long> {

    @Lock(LockModeType.PESSIMISTIC_WRITE)       // select ... for update
    Optional<Profile> findAndLockByUserId(Long userId);
}
