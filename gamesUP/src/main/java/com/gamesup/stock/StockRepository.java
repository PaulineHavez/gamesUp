package com.gamesup.stock;

import org.springframework.data.jpa.repository.JpaRepository;

/**
 * The stock's id is its edition's id (@MapsId): use findById(editionId)
 * to get the stock of an edition, no dedicated query is needed.
 */
public interface StockRepository extends JpaRepository<Stock, String> {
}
