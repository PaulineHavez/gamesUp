package com.gamesup.purchase;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.gamesup.purchase.dto.PurchaseResponse;
import com.gamesup.purchase.dto.UpdatePurchaseStatusRequest;

import jakarta.validation.Valid;

/**
 * Admin view of all the purchases (admin only, see SecurityConfiguration).
 * A user creates and changes their own purchases with MyPurchaseController.
 * No DELETE on purchases: the order history is kept (use archived).
 */
@RestController
@RequestMapping("/api")
public class PurchaseController {

    private final PurchaseService purchaseService;

    public PurchaseController(PurchaseService purchaseService) {
        this.purchaseService = purchaseService;
    }

    /** Returns any purchase. */
    @GetMapping("/purchases/{id}")
    public ResponseEntity<PurchaseResponse> getById(@PathVariable String id) {
        return ResponseEntity.ok(purchaseService.getById(id));
    }

    /** Returns all the purchases, one page at a time. */
    @GetMapping("/purchases")
    public ResponseEntity<Page<PurchaseResponse>> getAll(Pageable pageable) {
        return ResponseEntity.ok(purchaseService.getAll(pageable));
    }

    /** Returns the purchases of the given user. */
    @GetMapping("/users/{userId}/purchases")
    public ResponseEntity<Page<PurchaseResponse>> getByUser(@PathVariable String userId, Pageable pageable) {
        return ResponseEntity.ok(purchaseService.getByUser(userId, pageable));
    }

    /** Pays, delivers and/or archives the purchase (fields set to true). */
    @PatchMapping("/purchases/{id}")
    public ResponseEntity<PurchaseResponse> updateStatus(@PathVariable String id,
            @Valid @RequestBody UpdatePurchaseStatusRequest request) {
        return ResponseEntity.ok(purchaseService.updateStatus(id, request));
    }
}
