package com.twiggy.order;

import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

/** Every question names the user, so an order of someone else is simply not found. */
interface OrderRepository extends JpaRepository<PlacedOrder, Long> {

    Optional<PlacedOrder> findByIdAndUserId(Long id, Long userId);

    Optional<PlacedOrder> findFirstByUserIdOrderByIdDesc(Long userId);

    List<PlacedOrder> findTop20ByUserIdOrderByIdDesc(Long userId);
}
