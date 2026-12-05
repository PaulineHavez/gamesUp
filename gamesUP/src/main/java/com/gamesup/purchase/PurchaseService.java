package com.gamesup.purchase;

import java.util.Map;
import java.util.stream.Collectors;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.gamesup.purchase.dto.PurchaseLineRequest;
import com.gamesup.purchase.dto.PurchaseLineResponse;
import com.gamesup.purchase.dto.PurchaseResponse;
import com.gamesup.purchase.dto.CreatePurchaseRequest;
import com.gamesup.purchase.dto.UpdatePurchaseLineRequest;
import com.gamesup.purchase.dto.UpdatePurchaseStatusRequest;
import com.gamesup.purchase.exception.PurchaseAlreadyPaidException;
import com.gamesup.purchase.exception.PurchaseLineNotFoundException;
import com.gamesup.purchase.exception.PurchaseMustHaveLinesException;
import com.gamesup.purchase.exception.PurchaseNotFoundException;
import com.gamesup.purchase.exception.PurchaseNotPaidException;
import com.gamesup.game.Edition;
import com.gamesup.game.EditionService;
import com.gamesup.stock.StockService;
import com.gamesup.user.User;
import com.gamesup.user.UserService;

/**
 * Purchases and their lines (a composition: lines have no service of their own).
 * Purchases are never deleted: the order history is kept, use archived instead.
 *
 * <p>A user creates and changes only their own purchases: the methods that take a userId
 * look the purchase up with it, so the purchase of another user is "not found".
 *
 * <p>A loaded purchase is managed: changes are written by flush(). save() is only used for a
 * new purchase, because merging a managed purchase would copy its new lines instead of
 * persisting them, and the response would show lines without id.
 */
@Service
public class PurchaseService {

    private final PurchaseRepository purchaseRepository;
    private final PurchaseMapper purchaseMapper;
    private final UserService userService;
    private final EditionService editionService;
    private final StockService stockService;

    public PurchaseService(PurchaseRepository purchaseRepository, PurchaseMapper purchaseMapper,
            UserService userService, EditionService editionService, StockService stockService) {
        this.purchaseRepository = purchaseRepository;
        this.purchaseMapper = purchaseMapper;
        this.userService = userService;
        this.editionService = editionService;
        this.stockService = stockService;
    }

    /** Creates a purchase for the user; the stock is not touched here, it is only reserved when the purchase is paid. */
    @Transactional
    public PurchaseResponse create(String userId, CreatePurchaseRequest request) {
        User user = userService.findUserOrThrow(userId);
        Purchase purchase = purchaseMapper.toEntity(user);
        for (PurchaseLineRequest lineRequest : request.lines()) {
            addLine(purchase, lineRequest);
        }
        // Flush now so that ids and timestamps of the purchase and its lines are in the response
        return purchaseMapper.toResponse(purchaseRepository.saveAndFlush(purchase));
    }

    @Transactional(readOnly = true)
    public PurchaseResponse getById(String id) {
        return purchaseMapper.toResponse(findPurchaseOrThrow(id));
    }

    /**
     * Returns a purchase of the user.
     *
     * @throws PurchaseNotFoundException if the purchase does not exist or belongs to another user
     */
    @Transactional(readOnly = true)
    public PurchaseResponse getByIdForUser(String userId, String purchaseId) {
        return purchaseMapper.toResponse(findOwnedPurchaseOrThrow(userId, purchaseId));
    }

    @Transactional(readOnly = true)
    public Page<PurchaseResponse> getAll(Pageable pageable) {
        return purchaseRepository.findAll(pageable).map(purchaseMapper::toResponse);
    }

    @Transactional(readOnly = true)
    public Page<PurchaseResponse> getByUser(String userId, Pageable pageable) {
        userService.findUserOrThrow(userId);
        return purchaseRepository.findByUserId(userId, pageable).map(purchaseMapper::toResponse);
    }

    /**
     * Applies the requested steps in order: payment, delivery, archiving.
     * Each step already done is ignored, so a repeated request never removes stock twice.
     *
     * @throws com.gamesup.stock.exception.InsufficientStockException if the stock cannot cover
     *         the payment; nothing is changed then
     * @throws PurchaseNotPaidException if delivery is requested for an unpaid purchase
     */
    @Transactional
    public PurchaseResponse updateStatus(String id, UpdatePurchaseStatusRequest request) {
        Purchase purchase = findPurchaseOrThrow(id);
        if (Boolean.TRUE.equals(request.paid()) && !purchase.isPaid()) {
            pay(purchase);
        }
        if (Boolean.TRUE.equals(request.delivered()) && !purchase.isDelivered()) {
            deliver(purchase);
        }
        if (Boolean.TRUE.equals(request.archived())) {
            purchase.archive();
        }
        purchaseRepository.flush();
        return purchaseMapper.toResponse(purchase);
    }

    /**
     * Returns a line of a purchase of the user.
     *
     * @throws PurchaseNotFoundException if the purchase does not exist or belongs to another user
     */
    @Transactional(readOnly = true)
    public PurchaseLineResponse getLine(String userId, String purchaseId, String lineId) {
        Purchase purchase = findOwnedPurchaseOrThrow(userId, purchaseId);
        return purchaseMapper.toLineResponse(findLineOrThrow(purchase, lineId));
    }

    /**
     * Adds a line to a purchase of the user.
     *
     * @throws PurchaseNotFoundException if the purchase does not exist or belongs to another user
     * @throws PurchaseAlreadyPaidException if the purchase has been paid
     */
    @Transactional
    public PurchaseLineResponse addLine(String userId, String purchaseId, PurchaseLineRequest request) {
        Purchase purchase = findOwnedPurchaseOrThrow(userId, purchaseId);
        ensureNotPaid(purchase);
        PurchaseLine line = addLine(purchase, request);
        // The new line is persisted by cascade at flush: its id is then set
        purchaseRepository.flush();
        return purchaseMapper.toLineResponse(line);
    }

    /**
     * Changes the quantity of a line of a purchase of the user.
     *
     * @throws PurchaseNotFoundException if the purchase does not exist or belongs to another user
     * @throws PurchaseAlreadyPaidException if the purchase has been paid
     */
    @Transactional
    public PurchaseLineResponse changeLineQuantity(String userId, String purchaseId, String lineId,
            UpdatePurchaseLineRequest request) {
        Purchase purchase = findOwnedPurchaseOrThrow(userId, purchaseId);
        ensureNotPaid(purchase);
        PurchaseLine line = findLineOrThrow(purchase, lineId);
        line.changeQuantity(request.quantity());
        purchaseRepository.flush();
        return purchaseMapper.toLineResponse(line);
    }

    /**
     * Removes a line from a purchase of the user; the line is deleted by orphanRemoval at flush.
     *
     * @throws PurchaseNotFoundException if the purchase does not exist or belongs to another user
     * @throws PurchaseAlreadyPaidException if the purchase has been paid
     * @throws PurchaseMustHaveLinesException if it is the last line of the purchase
     */
    @Transactional
    public void removeLine(String userId, String purchaseId, String lineId) {
        Purchase purchase = findOwnedPurchaseOrThrow(userId, purchaseId);
        ensureNotPaid(purchase);
        PurchaseLine line = findLineOrThrow(purchase, lineId);
        if (purchase.getLines().size() == 1) {
            throw new PurchaseMustHaveLinesException(purchaseId);
        }
        purchase.removeLine(line);
    }

    private PurchaseLine addLine(Purchase purchase, PurchaseLineRequest request) {
        Edition edition = editionService.findEditionOrThrow(request.editionId());
        return purchase.newLine(edition, request.quantity());
    }

    /** Removes the ordered items from the stocks (all or nothing), then marks the purchase paid. */
    private void pay(Purchase purchase) {
        stockService.removePurchasedQuantities(sumQuantitiesByEdition(purchase));
        purchase.markAsPaid();
    }

    private void deliver(Purchase purchase) {
        if (!purchase.isPaid()) {
            throw new PurchaseNotPaidException(purchase.getId());
        }
        purchase.markAsDelivered();
    }

    /** Two lines may order the same edition: their quantities are added up. */
    private Map<String, Integer> sumQuantitiesByEdition(Purchase purchase) {
        return purchase.getLines().stream()
                .collect(Collectors.groupingBy(
                        line -> line.getEdition().getId(),
                        Collectors.summingInt(PurchaseLine::getQuantity)));
    }

    private void ensureNotPaid(Purchase purchase) {
        if (purchase.isPaid()) {
            throw new PurchaseAlreadyPaidException(purchase.getId());
        }
    }

    private PurchaseLine findLineOrThrow(Purchase purchase, String lineId) {
        return purchase.getLines().stream()
                .filter(line -> lineId.equals(line.getId()))
                .findFirst()
                .orElseThrow(() -> new PurchaseLineNotFoundException(purchase.getId(), lineId));
    }

    private Purchase findPurchaseOrThrow(String id) {
        return purchaseRepository.findById(id)
                .orElseThrow(() -> new PurchaseNotFoundException(id));
    }

    /** Loads the purchase only if it belongs to the user. */
    private Purchase findOwnedPurchaseOrThrow(String userId, String purchaseId) {
        return purchaseRepository.findByIdAndUserId(purchaseId, userId)
                // Throw "not found" rather than "forbidden": do not reveal that the purchase exists
                .orElseThrow(() -> new PurchaseNotFoundException(purchaseId));
    }
}
