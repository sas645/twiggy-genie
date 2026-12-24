package com.twiggy.order;

import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;

interface ConfirmationRepository extends JpaRepository<Confirmation, String> {

    Optional<Confirmation> findByIdAndUserId(String id, Long userId);

    /** Marks a confirmation as used. Check and change are one step in the database, so only one call can get a 1 back. */
    @Modifying
    @Query("update Confirmation c set c.orderId = :orderId where c.id = :id and c.userId = :userId and c.orderId is null")
    int use(String id, Long userId, Long orderId);
}
