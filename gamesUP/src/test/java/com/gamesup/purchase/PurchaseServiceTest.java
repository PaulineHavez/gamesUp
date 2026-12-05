package com.gamesup.purchase;

import static com.gamesup.common.TestDataFactory.PURCHASE_ID;
import static com.gamesup.common.TestDataFactory.EDITION_ID;
import static com.gamesup.common.TestDataFactory.EDITION_PRICE;
import static com.gamesup.common.TestDataFactory.FIXED_DATE;
import static com.gamesup.common.TestDataFactory.LINE_ID;
import static com.gamesup.common.TestDataFactory.OTHER_EDITION_ID;
import static com.gamesup.common.TestDataFactory.OTHER_EDITION_PRICE;
import static com.gamesup.common.TestDataFactory.OTHER_USER_ID;
import static com.gamesup.common.TestDataFactory.USER_ID;
import static com.gamesup.common.TestDataFactory.createDeliveredPurchase;
import static com.gamesup.common.TestDataFactory.createEdition;
import static com.gamesup.common.TestDataFactory.createOtherEdition;
import static com.gamesup.common.TestDataFactory.createPaidPurchase;
import static com.gamesup.common.TestDataFactory.createUnpaidPurchase;
import static com.gamesup.common.TestDataFactory.createUser;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyMap;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import java.util.List;
import java.util.Map;
import java.util.Optional;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.test.util.ReflectionTestUtils;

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
import com.gamesup.game.EditionService;
import com.gamesup.game.exception.EditionNotFoundException;
import com.gamesup.stock.StockService;
import com.gamesup.stock.exception.InsufficientStockException;
import com.gamesup.user.UserService;
import com.gamesup.user.exception.UserNotFoundException;

@ExtendWith(MockitoExtension.class)
class PurchaseServiceTest {

    private static final String OTHER_LINE_ID = "line-2";

    @Mock
    private PurchaseRepository purchaseRepository;

    @Mock
    private UserService userService;

    @Mock
    private EditionService editionService;

    @Mock
    private StockService stockService;

    // Real mapper: it has no dependency, so the tests also check the actual mapping and totals
    private final PurchaseMapper purchaseMapper = new PurchaseMapper();

    private PurchaseService purchaseService;

    @BeforeEach
    void setUp() {
        purchaseService = new PurchaseService(purchaseRepository, purchaseMapper, userService, editionService,
                stockService);
    }

    // ---------- create ----------

    @Test
    void create_shouldSaveUnpaidPurchaseWithLines_whenUserAndEditionsExist() {
        // Arrange
        CreatePurchaseRequest request = new CreatePurchaseRequest(List.of(
                new PurchaseLineRequest(EDITION_ID, 2),
                new PurchaseLineRequest(OTHER_EDITION_ID, 1)));
        when(userService.findUserOrThrow(USER_ID)).thenReturn(createUser());
        when(editionService.findEditionOrThrow(EDITION_ID)).thenReturn(createEdition());
        when(editionService.findEditionOrThrow(OTHER_EDITION_ID))
                .thenReturn(createOtherEdition());
        when(purchaseRepository.saveAndFlush(any(Purchase.class))).thenAnswer(invocation -> invocation.getArgument(0));

        // Act
        PurchaseResponse result = purchaseService.create(USER_ID, request);

        // Assert
        ArgumentCaptor<Purchase> savedPurchase = ArgumentCaptor.forClass(Purchase.class);
        verify(purchaseRepository).saveAndFlush(savedPurchase.capture());
        assertThat(savedPurchase.getValue().getLines()).hasSize(2);
        assertThat(result.userId()).isEqualTo(USER_ID);
        assertThat(result.paid()).isFalse();
        assertThat(result.delivered()).isFalse();
        assertThat(result.archived()).isFalse();
        assertThat(result.lines()).extracting(PurchaseLineResponse::editionId)
                .containsExactly(EDITION_ID, OTHER_EDITION_ID);
        // Unit price is copied from the edition price
        assertThat(result.lines()).extracting(PurchaseLineResponse::unitPrice)
                .containsExactly(EDITION_PRICE, OTHER_EDITION_PRICE);
        // 2 x 39.90 + 1 x 15.00
        assertThat(result.total()).isEqualByComparingTo("94.80");
    }

    @Test
    void create_shouldNotTouchStock_whenPurchaseIsCreated() {
        // Arrange
        CreatePurchaseRequest request = new CreatePurchaseRequest(
                List.of(new PurchaseLineRequest(EDITION_ID, 2)));
        when(userService.findUserOrThrow(USER_ID)).thenReturn(createUser());
        when(editionService.findEditionOrThrow(EDITION_ID)).thenReturn(createEdition());
        when(purchaseRepository.saveAndFlush(any(Purchase.class))).thenAnswer(invocation -> invocation.getArgument(0));

        // Act
        purchaseService.create(USER_ID, request);

        // Assert
        // The stock is only reserved when the purchase is paid
        verifyNoInteractions(stockService);
    }

    @Test
    void create_shouldThrowException_whenUserDoesNotExist() {
        // Arrange
        CreatePurchaseRequest request = new CreatePurchaseRequest(
                List.of(new PurchaseLineRequest(EDITION_ID, 2)));
        when(userService.findUserOrThrow(USER_ID)).thenThrow(new UserNotFoundException(USER_ID));

        // Act & Assert
        assertThatThrownBy(() -> purchaseService.create(USER_ID, request))
                .isInstanceOf(UserNotFoundException.class);
        verifyNoInteractions(editionService);
        verify(purchaseRepository, never()).saveAndFlush(any());
    }

    @Test
    void create_shouldThrowException_whenEditionDoesNotExist() {
        // Arrange
        CreatePurchaseRequest request = new CreatePurchaseRequest(
                List.of(new PurchaseLineRequest(EDITION_ID, 2)));
        when(userService.findUserOrThrow(USER_ID)).thenReturn(createUser());
        when(editionService.findEditionOrThrow(EDITION_ID)).thenThrow(new EditionNotFoundException(EDITION_ID));

        // Act & Assert
        assertThatThrownBy(() -> purchaseService.create(USER_ID, request))
                .isInstanceOf(EditionNotFoundException.class);
        verify(purchaseRepository, never()).saveAndFlush(any());
    }

    // ---------- getById ----------

    @Test
    void getById_shouldReturnPurchaseWithLinesAndTotal_whenPurchaseExists() {
        // Arrange
        Purchase purchase = createUnpaidPurchase();
        when(purchaseRepository.findById(PURCHASE_ID)).thenReturn(Optional.of(purchase));

        // Act
        PurchaseResponse result = purchaseService.getById(PURCHASE_ID);

        // Assert
        assertThat(result.id()).isEqualTo(PURCHASE_ID);
        assertThat(result.userId()).isEqualTo(USER_ID);
        assertThat(result.lines()).extracting(PurchaseLineResponse::id).containsExactly(LINE_ID);
        assertThat(result.total()).isEqualByComparingTo("79.80");
        assertThat(result.createdAt()).isEqualTo(FIXED_DATE);
    }

    @Test
    void getById_shouldThrowException_whenPurchaseDoesNotExist() {
        // Arrange
        when(purchaseRepository.findById(PURCHASE_ID)).thenReturn(Optional.empty());

        // Act & Assert
        assertThatThrownBy(() -> purchaseService.getById(PURCHASE_ID))
                .isInstanceOf(PurchaseNotFoundException.class)
                .hasMessageContaining(PURCHASE_ID);
    }

    // ---------- getByIdForUser ----------

    @Test
    void getByIdForUser_shouldReturnPurchase_whenPurchaseBelongsToUser() {
        // Arrange
        when(purchaseRepository.findByIdAndUserId(PURCHASE_ID, USER_ID)).thenReturn(Optional.of(createUnpaidPurchase()));

        // Act
        PurchaseResponse result = purchaseService.getByIdForUser(USER_ID, PURCHASE_ID);

        // Assert
        assertThat(result.id()).isEqualTo(PURCHASE_ID);
        assertThat(result.userId()).isEqualTo(USER_ID);
        assertThat(result.lines()).extracting(PurchaseLineResponse::id).containsExactly(LINE_ID);
    }

    @Test
    void getByIdForUser_shouldThrowException_whenPurchaseBelongsToAnotherUser() {
        // Arrange: the purchase of USER_ID is not found for OTHER_USER_ID
        when(purchaseRepository.findByIdAndUserId(PURCHASE_ID, OTHER_USER_ID)).thenReturn(Optional.empty());

        // Act & Assert
        assertThatThrownBy(() -> purchaseService.getByIdForUser(OTHER_USER_ID, PURCHASE_ID))
                .isInstanceOf(PurchaseNotFoundException.class)
                .hasMessageContaining(PURCHASE_ID);
    }

    // ---------- getAll ----------

    @Test
    void getAll_shouldReturnPageOfResponses() {
        // Arrange
        Pageable pageable = PageRequest.of(0, 10);
        when(purchaseRepository.findAll(pageable))
                .thenReturn(new PageImpl<>(List.of(createUnpaidPurchase()), pageable, 1));

        // Act
        Page<PurchaseResponse> result = purchaseService.getAll(pageable);

        // Assert
        assertThat(result.getTotalElements()).isEqualTo(1);
        assertThat(result.getContent()).extracting(PurchaseResponse::id).containsExactly(PURCHASE_ID);
    }

    @Test
    void getAll_shouldReturnEmptyPage_whenNoPurchase() {
        // Arrange
        Pageable pageable = PageRequest.of(0, 10);
        when(purchaseRepository.findAll(pageable)).thenReturn(Page.empty(pageable));

        // Act
        Page<PurchaseResponse> result = purchaseService.getAll(pageable);

        // Assert
        assertThat(result.getContent()).isEmpty();
        assertThat(result.getTotalElements()).isZero();
    }

    // ---------- getByUser ----------

    @Test
    void getByUser_shouldReturnPurchasesOfUser_whenUserExists() {
        // Arrange
        Pageable pageable = PageRequest.of(0, 10);
        when(userService.findUserOrThrow(USER_ID)).thenReturn(createUser());
        when(purchaseRepository.findByUserId(USER_ID, pageable))
                .thenReturn(new PageImpl<>(List.of(createUnpaidPurchase()), pageable, 1));

        // Act
        Page<PurchaseResponse> result = purchaseService.getByUser(USER_ID, pageable);

        // Assert
        assertThat(result.getContent()).extracting(PurchaseResponse::userId).containsExactly(USER_ID);
    }

    @Test
    void getByUser_shouldThrowException_whenUserDoesNotExist() {
        // Arrange
        Pageable pageable = PageRequest.of(0, 10);
        when(userService.findUserOrThrow(USER_ID)).thenThrow(new UserNotFoundException(USER_ID));

        // Act & Assert
        assertThatThrownBy(() -> purchaseService.getByUser(USER_ID, pageable))
                .isInstanceOf(UserNotFoundException.class);
        verify(purchaseRepository, never()).findByUserId(anyString(), any(Pageable.class));
    }

    // ---------- updateStatus ----------

    @Test
    void updateStatus_shouldRemoveStockAndMarkAsPaid_whenPaymentIsRequested() {
        // Arrange
        Purchase purchase = createUnpaidPurchase();
        when(purchaseRepository.findById(PURCHASE_ID)).thenReturn(Optional.of(purchase));

        // Act
        PurchaseResponse result = purchaseService.updateStatus(PURCHASE_ID,
                new UpdatePurchaseStatusRequest(true, null, null));

        // Assert
        verify(stockService).removePurchasedQuantities(Map.of(EDITION_ID, 2));
        assertThat(result.paid()).isTrue();
        assertThat(result.delivered()).isFalse();
    }

    @Test
    void updateStatus_shouldSumQuantitiesPerEdition_whenTwoLinesOrderSameEdition() {
        // Arrange
        // The purchase already has a line of LINE_QUANTITY (2) x EDITION_ID
        Purchase purchase = createUnpaidPurchase();
        purchase.newLine(createEdition(), 3);
        purchase.newLine(createOtherEdition(), 1);
        when(purchaseRepository.findById(PURCHASE_ID)).thenReturn(Optional.of(purchase));

        // Act
        purchaseService.updateStatus(PURCHASE_ID, new UpdatePurchaseStatusRequest(true, null, null));

        // Assert
        verify(stockService).removePurchasedQuantities(Map.of(EDITION_ID, 5, OTHER_EDITION_ID, 1));
    }

    @Test
    void updateStatus_shouldNotRemoveStockTwice_whenPurchaseIsAlreadyPaid() {
        // Arrange
        Purchase purchase = createPaidPurchase();
        when(purchaseRepository.findById(PURCHASE_ID)).thenReturn(Optional.of(purchase));

        // Act
        PurchaseResponse result = purchaseService.updateStatus(PURCHASE_ID,
                new UpdatePurchaseStatusRequest(true, null, null));

        // Assert
        assertThat(result.paid()).isTrue();
        verifyNoInteractions(stockService);
    }

    @Test
    void updateStatus_shouldNotMarkAsPaid_whenStockIsInsufficient() {
        // Arrange
        Purchase purchase = createUnpaidPurchase();
        when(purchaseRepository.findById(PURCHASE_ID)).thenReturn(Optional.of(purchase));
        doThrow(new InsufficientStockException(EDITION_ID, 2, 1))
                .when(stockService).removePurchasedQuantities(anyMap());

        // Act & Assert
        assertThatThrownBy(() -> purchaseService.updateStatus(PURCHASE_ID,
                new UpdatePurchaseStatusRequest(true, true, true)))
                .isInstanceOf(InsufficientStockException.class);
        assertThat(purchase.isPaid()).isFalse();
        assertThat(purchase.isDelivered()).isFalse();
        assertThat(purchase.isArchived()).isFalse();
    }

    @Test
    void updateStatus_shouldMarkAsDelivered_whenPurchaseIsPaid() {
        // Arrange
        Purchase purchase = createPaidPurchase();
        when(purchaseRepository.findById(PURCHASE_ID)).thenReturn(Optional.of(purchase));

        // Act
        PurchaseResponse result = purchaseService.updateStatus(PURCHASE_ID,
                new UpdatePurchaseStatusRequest(null, true, null));

        // Assert
        assertThat(result.delivered()).isTrue();
        verifyNoInteractions(stockService);
    }

    @Test
    void updateStatus_shouldPayThenDeliver_whenBothAreRequestedTogether() {
        // Arrange
        Purchase purchase = createUnpaidPurchase();
        when(purchaseRepository.findById(PURCHASE_ID)).thenReturn(Optional.of(purchase));

        // Act
        PurchaseResponse result = purchaseService.updateStatus(PURCHASE_ID,
                new UpdatePurchaseStatusRequest(true, true, null));

        // Assert
        verify(stockService).removePurchasedQuantities(Map.of(EDITION_ID, 2));
        assertThat(result.paid()).isTrue();
        assertThat(result.delivered()).isTrue();
    }

    @Test
    void updateStatus_shouldThrowException_whenDeliveryIsRequestedForUnpaidPurchase() {
        // Arrange
        Purchase purchase = createUnpaidPurchase();
        when(purchaseRepository.findById(PURCHASE_ID)).thenReturn(Optional.of(purchase));

        // Act & Assert
        assertThatThrownBy(() -> purchaseService.updateStatus(PURCHASE_ID,
                new UpdatePurchaseStatusRequest(null, true, null)))
                .isInstanceOf(PurchaseNotPaidException.class)
                .hasMessageContaining(PURCHASE_ID);
        assertThat(purchase.isDelivered()).isFalse();
    }

    @Test
    void updateStatus_shouldIgnoreDelivery_whenPurchaseIsAlreadyDelivered() {
        // Arrange
        Purchase purchase = createDeliveredPurchase();
        when(purchaseRepository.findById(PURCHASE_ID)).thenReturn(Optional.of(purchase));

        // Act
        PurchaseResponse result = purchaseService.updateStatus(PURCHASE_ID,
                new UpdatePurchaseStatusRequest(null, true, null));

        // Assert
        assertThat(result.delivered()).isTrue();
    }

    @Test
    void updateStatus_shouldArchivePurchase_whenArchivingIsRequested() {
        // Arrange
        Purchase purchase = createUnpaidPurchase();
        when(purchaseRepository.findById(PURCHASE_ID)).thenReturn(Optional.of(purchase));

        // Act
        PurchaseResponse result = purchaseService.updateStatus(PURCHASE_ID,
                new UpdatePurchaseStatusRequest(null, null, true));

        // Assert
        assertThat(result.archived()).isTrue();
        assertThat(result.paid()).isFalse();
        verifyNoInteractions(stockService);
    }

    @Test
    void updateStatus_shouldChangeNothing_whenAllFieldsAreNull() {
        // Arrange
        Purchase purchase = createUnpaidPurchase();
        when(purchaseRepository.findById(PURCHASE_ID)).thenReturn(Optional.of(purchase));

        // Act
        PurchaseResponse result = purchaseService.updateStatus(PURCHASE_ID,
                new UpdatePurchaseStatusRequest(null, null, null));

        // Assert
        assertThat(result.paid()).isFalse();
        assertThat(result.delivered()).isFalse();
        assertThat(result.archived()).isFalse();
        verifyNoInteractions(stockService);
    }

    @Test
    void updateStatus_shouldThrowException_whenPurchaseDoesNotExist() {
        // Arrange
        when(purchaseRepository.findById(PURCHASE_ID)).thenReturn(Optional.empty());

        // Act & Assert
        assertThatThrownBy(() -> purchaseService.updateStatus(PURCHASE_ID,
                new UpdatePurchaseStatusRequest(true, null, null)))
                .isInstanceOf(PurchaseNotFoundException.class);
        verifyNoInteractions(stockService);
    }

    // ---------- getLine ----------

    @Test
    void getLine_shouldReturnLine_whenLineBelongsToPurchase() {
        // Arrange
        when(purchaseRepository.findByIdAndUserId(PURCHASE_ID, USER_ID)).thenReturn(Optional.of(createUnpaidPurchase()));

        // Act
        PurchaseLineResponse result = purchaseService.getLine(USER_ID, PURCHASE_ID, LINE_ID);

        // Assert
        assertThat(result.id()).isEqualTo(LINE_ID);
        assertThat(result.editionId()).isEqualTo(EDITION_ID);
        assertThat(result.quantity()).isEqualTo(2);
        assertThat(result.unitPrice()).isEqualByComparingTo(EDITION_PRICE);
        assertThat(result.total()).isEqualByComparingTo("79.80");
    }

    @Test
    void getLine_shouldThrowException_whenLineIsNotInPurchase() {
        // Arrange
        when(purchaseRepository.findByIdAndUserId(PURCHASE_ID, USER_ID)).thenReturn(Optional.of(createUnpaidPurchase()));

        // Act & Assert
        assertThatThrownBy(() -> purchaseService.getLine(USER_ID, PURCHASE_ID, "unknown-line"))
                .isInstanceOf(PurchaseLineNotFoundException.class)
                .hasMessageContaining("unknown-line")
                .hasMessageContaining(PURCHASE_ID);
    }

    @Test
    void getLine_shouldThrowException_whenPurchaseDoesNotExist() {
        // Arrange
        when(purchaseRepository.findByIdAndUserId(PURCHASE_ID, USER_ID)).thenReturn(Optional.empty());

        // Act & Assert
        assertThatThrownBy(() -> purchaseService.getLine(USER_ID, PURCHASE_ID, LINE_ID))
                .isInstanceOf(PurchaseNotFoundException.class);
    }

    @Test
    void getLine_shouldThrowException_whenPurchaseBelongsToAnotherUser() {
        // Arrange: the purchase of USER_ID is not found for OTHER_USER_ID
        when(purchaseRepository.findByIdAndUserId(PURCHASE_ID, OTHER_USER_ID)).thenReturn(Optional.empty());

        // Act & Assert
        assertThatThrownBy(() -> purchaseService.getLine(OTHER_USER_ID, PURCHASE_ID, LINE_ID))
                .isInstanceOf(PurchaseNotFoundException.class)
                .hasMessageContaining(PURCHASE_ID);
    }

    // ---------- addLine ----------

    @Test
    void addLine_shouldAddLineWithEditionPrice_whenPurchaseIsNotPaid() {
        // Arrange
        Purchase purchase = createUnpaidPurchase();
        when(purchaseRepository.findByIdAndUserId(PURCHASE_ID, USER_ID)).thenReturn(Optional.of(purchase));
        when(editionService.findEditionOrThrow(OTHER_EDITION_ID))
                .thenReturn(createOtherEdition());

        // Act
        PurchaseLineResponse result = purchaseService.addLine(USER_ID, PURCHASE_ID,
                new PurchaseLineRequest(OTHER_EDITION_ID, 3));

        // Assert
        assertThat(purchase.getLines()).hasSize(2);
        assertThat(result.editionId()).isEqualTo(OTHER_EDITION_ID);
        assertThat(result.quantity()).isEqualTo(3);
        assertThat(result.unitPrice()).isEqualByComparingTo(OTHER_EDITION_PRICE);
        assertThat(result.total()).isEqualByComparingTo("45.00");
    }

    @Test
    void addLine_shouldThrowException_whenPurchaseIsPaid() {
        // Arrange
        Purchase purchase = createPaidPurchase();
        when(purchaseRepository.findByIdAndUserId(PURCHASE_ID, USER_ID)).thenReturn(Optional.of(purchase));

        // Act & Assert
        assertThatThrownBy(() -> purchaseService.addLine(USER_ID, PURCHASE_ID, new PurchaseLineRequest(OTHER_EDITION_ID, 3)))
                .isInstanceOf(PurchaseAlreadyPaidException.class)
                .hasMessageContaining(PURCHASE_ID);
        assertThat(purchase.getLines()).hasSize(1);
        verifyNoInteractions(editionService);
    }

    @Test
    void addLine_shouldThrowException_whenEditionDoesNotExist() {
        // Arrange
        Purchase purchase = createUnpaidPurchase();
        when(purchaseRepository.findByIdAndUserId(PURCHASE_ID, USER_ID)).thenReturn(Optional.of(purchase));
        when(editionService.findEditionOrThrow(OTHER_EDITION_ID))
                .thenThrow(new EditionNotFoundException(OTHER_EDITION_ID));

        // Act & Assert
        assertThatThrownBy(() -> purchaseService.addLine(USER_ID, PURCHASE_ID, new PurchaseLineRequest(OTHER_EDITION_ID, 3)))
                .isInstanceOf(EditionNotFoundException.class);
        assertThat(purchase.getLines()).hasSize(1);
    }

    @Test
    void addLine_shouldThrowException_whenPurchaseDoesNotExist() {
        // Arrange
        when(purchaseRepository.findByIdAndUserId(PURCHASE_ID, USER_ID)).thenReturn(Optional.empty());

        // Act & Assert
        assertThatThrownBy(() -> purchaseService.addLine(USER_ID, PURCHASE_ID, new PurchaseLineRequest(EDITION_ID, 1)))
                .isInstanceOf(PurchaseNotFoundException.class);
        verifyNoInteractions(editionService);
    }

    @Test
    void addLine_shouldThrowException_whenPurchaseBelongsToAnotherUser() {
        // Arrange: the purchase of USER_ID is not found for OTHER_USER_ID
        when(purchaseRepository.findByIdAndUserId(PURCHASE_ID, OTHER_USER_ID)).thenReturn(Optional.empty());

        // Act & Assert
        assertThatThrownBy(() -> purchaseService.addLine(OTHER_USER_ID, PURCHASE_ID,
                new PurchaseLineRequest(EDITION_ID, 1)))
                .isInstanceOf(PurchaseNotFoundException.class);
        verifyNoInteractions(editionService);
    }

    // ---------- changeLineQuantity ----------

    @Test
    void changeLineQuantity_shouldUpdateQuantityAndTotal_whenPurchaseIsNotPaid() {
        // Arrange
        Purchase purchase = createUnpaidPurchase();
        when(purchaseRepository.findByIdAndUserId(PURCHASE_ID, USER_ID)).thenReturn(Optional.of(purchase));

        // Act
        PurchaseLineResponse result = purchaseService.changeLineQuantity(USER_ID, PURCHASE_ID, LINE_ID,
                new UpdatePurchaseLineRequest(5));

        // Assert
        assertThat(result.quantity()).isEqualTo(5);
        // The unit price stays frozen, only the total follows the quantity
        assertThat(result.unitPrice()).isEqualByComparingTo(EDITION_PRICE);
        assertThat(result.total()).isEqualByComparingTo("199.50");
    }

    @Test
    void changeLineQuantity_shouldThrowException_whenPurchaseIsPaid() {
        // Arrange
        Purchase purchase = createPaidPurchase();
        when(purchaseRepository.findByIdAndUserId(PURCHASE_ID, USER_ID)).thenReturn(Optional.of(purchase));

        // Act & Assert
        assertThatThrownBy(() -> purchaseService.changeLineQuantity(USER_ID, PURCHASE_ID, LINE_ID,
                new UpdatePurchaseLineRequest(5)))
                .isInstanceOf(PurchaseAlreadyPaidException.class);
        assertThat(purchase.getLines().get(0).getQuantity()).isEqualTo(2);
    }

    @Test
    void changeLineQuantity_shouldThrowException_whenLineIsNotInPurchase() {
        // Arrange
        when(purchaseRepository.findByIdAndUserId(PURCHASE_ID, USER_ID)).thenReturn(Optional.of(createUnpaidPurchase()));

        // Act & Assert
        assertThatThrownBy(() -> purchaseService.changeLineQuantity(USER_ID, PURCHASE_ID, "unknown-line",
                new UpdatePurchaseLineRequest(5)))
                .isInstanceOf(PurchaseLineNotFoundException.class);
    }

    @Test
    void changeLineQuantity_shouldThrowException_whenPurchaseDoesNotExist() {
        // Arrange
        when(purchaseRepository.findByIdAndUserId(PURCHASE_ID, USER_ID)).thenReturn(Optional.empty());

        // Act & Assert
        assertThatThrownBy(() -> purchaseService.changeLineQuantity(USER_ID, PURCHASE_ID, LINE_ID,
                new UpdatePurchaseLineRequest(5)))
                .isInstanceOf(PurchaseNotFoundException.class);
    }

    @Test
    void changeLineQuantity_shouldThrowException_whenPurchaseBelongsToAnotherUser() {
        // Arrange: the purchase of USER_ID is not found for OTHER_USER_ID
        when(purchaseRepository.findByIdAndUserId(PURCHASE_ID, OTHER_USER_ID)).thenReturn(Optional.empty());

        // Act & Assert
        assertThatThrownBy(() -> purchaseService.changeLineQuantity(OTHER_USER_ID, PURCHASE_ID, LINE_ID,
                new UpdatePurchaseLineRequest(5)))
                .isInstanceOf(PurchaseNotFoundException.class);
    }

    // ---------- removeLine ----------

    @Test
    void removeLine_shouldRemoveLine_whenPurchaseHasOtherLines() {
        // Arrange
        Purchase purchase = createUnpaidPurchase();
        PurchaseLine otherLine = purchase.newLine(createOtherEdition(), 1);
        ReflectionTestUtils.setField(otherLine, "id", OTHER_LINE_ID);
        when(purchaseRepository.findByIdAndUserId(PURCHASE_ID, USER_ID)).thenReturn(Optional.of(purchase));

        // Act
        purchaseService.removeLine(USER_ID, PURCHASE_ID, LINE_ID);

        // Assert
        assertThat(purchase.getLines()).extracting(PurchaseLine::getId).containsExactly(OTHER_LINE_ID);
    }

    @Test
    void removeLine_shouldThrowException_whenItIsTheLastLine() {
        // Arrange
        Purchase purchase = createUnpaidPurchase();
        when(purchaseRepository.findByIdAndUserId(PURCHASE_ID, USER_ID)).thenReturn(Optional.of(purchase));

        // Act & Assert
        assertThatThrownBy(() -> purchaseService.removeLine(USER_ID, PURCHASE_ID, LINE_ID))
                .isInstanceOf(PurchaseMustHaveLinesException.class)
                .hasMessageContaining(PURCHASE_ID);
        assertThat(purchase.getLines()).hasSize(1);
    }

    @Test
    void removeLine_shouldThrowException_whenPurchaseIsPaid() {
        // Arrange
        Purchase purchase = createPaidPurchase();
        PurchaseLine otherLine = purchase.newLine(createOtherEdition(), 1);
        ReflectionTestUtils.setField(otherLine, "id", OTHER_LINE_ID);
        when(purchaseRepository.findByIdAndUserId(PURCHASE_ID, USER_ID)).thenReturn(Optional.of(purchase));

        // Act & Assert
        assertThatThrownBy(() -> purchaseService.removeLine(USER_ID, PURCHASE_ID, LINE_ID))
                .isInstanceOf(PurchaseAlreadyPaidException.class);
        assertThat(purchase.getLines()).hasSize(2);
    }

    @Test
    void removeLine_shouldThrowException_whenLineIsNotInPurchase() {
        // Arrange
        Purchase purchase = createUnpaidPurchase();
        when(purchaseRepository.findByIdAndUserId(PURCHASE_ID, USER_ID)).thenReturn(Optional.of(purchase));

        // Act & Assert
        assertThatThrownBy(() -> purchaseService.removeLine(USER_ID, PURCHASE_ID, "unknown-line"))
                .isInstanceOf(PurchaseLineNotFoundException.class);
        assertThat(purchase.getLines()).hasSize(1);
    }

    @Test
    void removeLine_shouldThrowException_whenPurchaseDoesNotExist() {
        // Arrange
        when(purchaseRepository.findByIdAndUserId(PURCHASE_ID, USER_ID)).thenReturn(Optional.empty());

        // Act & Assert
        assertThatThrownBy(() -> purchaseService.removeLine(USER_ID, PURCHASE_ID, LINE_ID))
                .isInstanceOf(PurchaseNotFoundException.class);
    }

    @Test
    void removeLine_shouldThrowException_whenPurchaseBelongsToAnotherUser() {
        // Arrange: the purchase of USER_ID is not found for OTHER_USER_ID
        when(purchaseRepository.findByIdAndUserId(PURCHASE_ID, OTHER_USER_ID)).thenReturn(Optional.empty());

        // Act & Assert
        assertThatThrownBy(() -> purchaseService.removeLine(OTHER_USER_ID, PURCHASE_ID, LINE_ID))
                .isInstanceOf(PurchaseNotFoundException.class);
    }
}
