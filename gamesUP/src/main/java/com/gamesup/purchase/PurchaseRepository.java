package com.gamesup.purchase;

import java.util.Optional;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

public interface PurchaseRepository extends JpaRepository<Purchase, String> {

    Page<Purchase> findByUserId(String userId, Pageable pageable);

    /** Finds the purchase only if it belongs to the user: the ownership check is part of the query. */
    Optional<Purchase> findByIdAndUserId(String id, String userId);
}
