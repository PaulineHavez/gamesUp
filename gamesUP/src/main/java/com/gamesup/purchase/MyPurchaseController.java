package com.gamesup.purchase;

import java.net.URI;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.servlet.support.ServletUriComponentsBuilder;

import com.gamesup.purchase.dto.PurchaseLineRequest;
import com.gamesup.purchase.dto.PurchaseLineResponse;
import com.gamesup.purchase.dto.PurchaseResponse;
import com.gamesup.purchase.dto.CreatePurchaseRequest;
import com.gamesup.purchase.dto.UpdatePurchaseLineRequest;

import jakarta.validation.Valid;

/**
 * Purchases of the signed-in user. The user is the subject of the access token (their id),
 * never an id sent by the client: the purchase of another user answers 404.
 */
@RestController
@RequestMapping("/api/me/purchases")
public class MyPurchaseController {

    private final PurchaseService purchaseService;

    public MyPurchaseController(PurchaseService purchaseService) {
        this.purchaseService = purchaseService;
    }

    /** Creates a purchase for the signed-in user. */
    @PostMapping
    public ResponseEntity<PurchaseResponse> create(@AuthenticationPrincipal Jwt jwt,
            @Valid @RequestBody CreatePurchaseRequest request) {
        PurchaseResponse response = purchaseService.create(jwt.getSubject(), request);
        URI location = ServletUriComponentsBuilder.fromCurrentRequest()
                .path("/{id}")
                .buildAndExpand(response.id())
                .toUri();
        return ResponseEntity.created(location).body(response);
    }

    /** Returns the purchases of the signed-in user, one page at a time. */
    @GetMapping
    public ResponseEntity<Page<PurchaseResponse>> getAll(@AuthenticationPrincipal Jwt jwt, Pageable pageable) {
        return ResponseEntity.ok(purchaseService.getByUser(jwt.getSubject(), pageable));
    }

    /** Returns one purchase of the signed-in user. */
    @GetMapping("/{id}")
    public ResponseEntity<PurchaseResponse> getById(@AuthenticationPrincipal Jwt jwt, @PathVariable String id) {
        return ResponseEntity.ok(purchaseService.getByIdForUser(jwt.getSubject(), id));
    }

    /** Adds a line to an unpaid purchase of the signed-in user. */
    @PostMapping("/{purchaseId}/lines")
    public ResponseEntity<PurchaseLineResponse> addLine(@AuthenticationPrincipal Jwt jwt,
            @PathVariable String purchaseId, @Valid @RequestBody PurchaseLineRequest request) {
        PurchaseLineResponse response = purchaseService.addLine(jwt.getSubject(), purchaseId, request);
        URI location = ServletUriComponentsBuilder.fromCurrentRequest()
                .path("/{lineId}")
                .buildAndExpand(response.id())
                .toUri();
        return ResponseEntity.created(location).body(response);
    }

    /** Returns one line of a purchase of the signed-in user. */
    @GetMapping("/{purchaseId}/lines/{lineId}")
    public ResponseEntity<PurchaseLineResponse> getLine(@AuthenticationPrincipal Jwt jwt,
            @PathVariable String purchaseId, @PathVariable String lineId) {
        return ResponseEntity.ok(purchaseService.getLine(jwt.getSubject(), purchaseId, lineId));
    }

    /** Changes the quantity of a line of an unpaid purchase of the signed-in user. */
    @PutMapping("/{purchaseId}/lines/{lineId}")
    public ResponseEntity<PurchaseLineResponse> changeLineQuantity(@AuthenticationPrincipal Jwt jwt,
            @PathVariable String purchaseId, @PathVariable String lineId,
            @Valid @RequestBody UpdatePurchaseLineRequest request) {
        return ResponseEntity.ok(purchaseService.changeLineQuantity(jwt.getSubject(), purchaseId, lineId, request));
    }

    /** Removes a line from an unpaid purchase of the signed-in user. */
    @DeleteMapping("/{purchaseId}/lines/{lineId}")
    public ResponseEntity<Void> removeLine(@AuthenticationPrincipal Jwt jwt,
            @PathVariable String purchaseId, @PathVariable String lineId) {
        purchaseService.removeLine(jwt.getSubject(), purchaseId, lineId);
        return ResponseEntity.noContent().build();
    }
}
