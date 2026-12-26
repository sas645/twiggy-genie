package com.twiggy.group;

import java.time.Instant;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;

interface GroupOrderRepository extends JpaRepository<GroupOrder, String> {

    Optional<GroupOrder> findFirstByHostIdOrderByClosesAtDesc(Long hostId);

    /** Only the host's id, so that we can lock the host's cart first and read the group after that. */
    @Query("select g.hostId from GroupOrder g where g.code = :code")
    Optional<Long> hostOf(String code);

    /** An order after the link was made means: the food is on its way, the link has done its job. */
    @Query("select count(o) > 0 from PlacedOrder o where o.userId = :hostId and o.placedAt >= :since")
    boolean hasOrderedSince(Long hostId, Instant since);

    /** "undo" in the host's chat would bring back the cart from before a friend's dish, and the dish would be lost. */
    @Modifying
    @Query("update Conversation c set c.cartBefore = null where c.userId = :hostId")
    void forgetUndo(Long hostId);
}
