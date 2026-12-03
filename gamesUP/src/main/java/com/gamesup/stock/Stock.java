package com.gamesup.stock;

import java.time.LocalDateTime;
import java.util.Objects;

import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.UpdateTimestamp;

import com.gamesup.game.Edition;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.MapsId;
import jakarta.persistence.OneToOne;
import jakarta.persistence.Table;

/**
 * Stock of one edition (0..1 per edition). Quantity and status only change
 * through increaseQuantity / decreaseQuantity so they always stay consistent.
 *
 * <p>Shared primary key (@MapsId): the stock's id IS its edition's id. There is no extra
 * column, the primary key guarantees at most one stock per edition, and an edition's stock
 * is found with {@code stockRepository.findById(editionId)}.
 */
@Entity
@Table(name = "STOCKS")
public class Stock {

    /** Not generated: copied from the edition by @MapsId when the stock is saved. */
    @Id
    private String id;

    @Column(nullable = false)
    private int quantity;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private InventoryStatus status = InventoryStatus.UNAVAILABLE;

    /**
     * Owning side, unidirectional: Edition does not map its stock, because the inverse side
     * of a @OneToOne is loaded eagerly by Hibernate even when marked LAZY.
     * Its column edition_id is both the primary key and the foreign key to editions.
     */
    @MapsId
    @OneToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "edition_id")
    private Edition edition;

    /** Set by Hibernate on insert, never updated. No setter: a hand-set value would be ignored. */
    @CreationTimestamp
    @Column(nullable = false, updatable = false)
    private LocalDateTime createdAt;

    /** Set by Hibernate on every write. No setter: a hand-set value would be overwritten. */
    @UpdateTimestamp
    private LocalDateTime updatedAt;

    /** Required by JPA only: a stock always needs its edition, see the other constructor. */
    protected Stock() {
    }

    /**
     * No id parameter: the id comes from the edition (@MapsId).
     * Rejects a negative quantity right away, instead of waiting for the database CHECK at flush time.
     *
     * @throws IllegalArgumentException if the quantity is negative (0 is allowed: out of stock)
     */
    public Stock(int quantity, Edition edition, LocalDateTime createdAt, LocalDateTime updatedAt) {
        if (quantity < 0) {
            throw new IllegalArgumentException("Stock quantity cannot be negative, got " + quantity);
        }
        this.quantity = quantity;
        this.edition = Objects.requireNonNull(edition, "Stock edition is required");
        this.createdAt = createdAt;
        this.updatedAt = updatedAt;
        refreshStatus();
    }

    public String getId() {
        return id;
    }

    public int getQuantity() {
        return quantity;
    }

    public InventoryStatus getStatus() {
        return status;
    }

    public Edition getEdition() {
        return edition;
    }

    public LocalDateTime getCreatedAt() {
        return createdAt;
    }

    public LocalDateTime getUpdatedAt() {
        return updatedAt;
    }

    public void increaseQuantity(int amount) {
        requirePositive(amount);
        quantity += amount;
        refreshStatus();
    }

    /**
     * @throws IllegalStateException if the stock holds less than the requested amount
     */
    public void decreaseQuantity(int amount) {
        requirePositive(amount);
        if (amount > quantity) {
            throw new IllegalStateException(
                    "Cannot remove " + amount + " item(s): only " + quantity + " in stock");
        }
        quantity -= amount;
        refreshStatus();
    }

    public boolean isAvailable(int requestedQuantity) {
        return status == InventoryStatus.AVAILABLE && quantity >= requestedQuantity;
    }

    private void refreshStatus() {
        status = quantity > 0 ? InventoryStatus.AVAILABLE : InventoryStatus.UNAVAILABLE;
    }

    private static void requirePositive(int amount) {
        if (amount <= 0) {
            throw new IllegalArgumentException("Amount must be positive, got " + amount);
        }
    }

    /**
     * Entity identity is the database id: two instances are equal when they share the same non-null id.
     * Uses instanceof and getId() so it also works with Hibernate proxies; an unsaved entity
     * (null id) is only equal to itself.
     */
    @Override
    public boolean equals(Object other) {
        if (this == other) {
            return true;
        }
        if (!(other instanceof Stock stock)) {
            return false;
        }
        return id != null && id.equals(stock.getId());
    }

    /**
     * Constant per class: the hash must not change when the id is generated at save time,
     * otherwise the entity would be "lost" in a HashSet (e.g. Author#games).
     */
    @Override
    public int hashCode() {
        return Stock.class.hashCode();
    }

    @Override
    public String toString() {
        return "Stock [id=" + id + ", quantity=" + quantity + ", status=" + status + ", createdAt=" + createdAt + ", updatedAt=" + updatedAt + "]";
    }
}
