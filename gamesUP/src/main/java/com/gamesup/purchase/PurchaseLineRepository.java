package com.gamesup.purchase;

import java.util.List;

import org.springframework.data.jpa.repository.JpaRepository;

public interface PurchaseLineRepository extends JpaRepository<PurchaseLine, String> {

    List<PurchaseLine> findByPurchaseId(String purchaseId);

    /** True when the edition is ordered in at least one purchase: it must then be kept. */
    boolean existsByEditionId(String editionId);

    /** True when one of the game's editions is ordered in at least one purchase. */
    boolean existsByEditionGameId(String gameId);
}
