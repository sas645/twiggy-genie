package com.twiggy.order;

import org.springframework.data.jpa.repository.JpaRepository;

interface ReconfirmationTokenRepository extends JpaRepository<ReconfirmationToken, String> {
}
