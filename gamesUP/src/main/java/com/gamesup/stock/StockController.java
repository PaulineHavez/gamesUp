package com.gamesup.stock;

import java.net.URI;

import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.servlet.support.ServletUriComponentsBuilder;

import com.gamesup.stock.dto.CreateStockRequest;
import com.gamesup.stock.dto.StockResponse;
import com.gamesup.stock.dto.UpdateStockQuantityRequest;

import jakarta.validation.Valid;

/**
 * An edition has at most one stock: it is a singular sub-resource of the edition.
 */
@RestController
@RequestMapping("/api/editions/{editionId}/stock")
public class StockController {

    private final StockService stockService;

    public StockController(StockService stockService) {
        this.stockService = stockService;
    }

    @PostMapping
    public ResponseEntity<StockResponse> create(@PathVariable String editionId,
            @Valid @RequestBody CreateStockRequest request) {
        StockResponse response = stockService.create(editionId, request);
        URI location = ServletUriComponentsBuilder.fromCurrentRequest().build().toUri();
        return ResponseEntity.created(location).body(response);
    }

    @GetMapping
    public ResponseEntity<StockResponse> getByEdition(@PathVariable String editionId) {
        return ResponseEntity.ok(stockService.getByEdition(editionId));
    }

    /** Adds (positive quantityChange) or removes (negative) items. */
    @PatchMapping
    public ResponseEntity<StockResponse> updateQuantity(@PathVariable String editionId,
            @Valid @RequestBody UpdateStockQuantityRequest request) {
        return ResponseEntity.ok(stockService.updateQuantity(editionId, request));
    }

    @DeleteMapping
    public ResponseEntity<Void> delete(@PathVariable String editionId) {
        stockService.delete(editionId);
        return ResponseEntity.noContent().build();
    }
}
