package com.gamesup.purchase;

import static com.gamesup.common.TestDataFactory.PURCHASE_ID;
import static com.gamesup.common.TestDataFactory.EDITION_ID;
import static com.gamesup.common.TestDataFactory.EDITION_PRICE;
import static com.gamesup.common.TestDataFactory.FIXED_DATE;
import static com.gamesup.common.TestDataFactory.LINE_ID;
import static com.gamesup.common.TestDataFactory.LINE_QUANTITY;
import static com.gamesup.common.TestDataFactory.USER_ID;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.when;

import java.math.BigDecimal;
import java.util.List;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;

import com.gamesup.purchase.dto.PurchaseLineResponse;
import com.gamesup.purchase.dto.PurchaseResponse;
import com.gamesup.purchase.dto.UpdatePurchaseStatusRequest;
import com.gamesup.purchase.exception.PurchaseNotFoundException;
import com.gamesup.purchase.exception.PurchaseNotPaidException;
import com.gamesup.stock.exception.InsufficientStockException;
import com.gamesup.user.exception.UserNotFoundException;

@ExtendWith(MockitoExtension.class)
class PurchaseControllerTest {

    private static final BigDecimal LINE_TOTAL = EDITION_PRICE.multiply(BigDecimal.valueOf(LINE_QUANTITY));
    private static final PurchaseResponse PURCHASE_RESPONSE = new PurchaseResponse(PURCHASE_ID, USER_ID, false, false,
            false, List.of(new PurchaseLineResponse(LINE_ID, EDITION_ID, LINE_QUANTITY, EDITION_PRICE, LINE_TOTAL,
                    FIXED_DATE, FIXED_DATE)),
            LINE_TOTAL, FIXED_DATE, FIXED_DATE);

    @Mock
    private PurchaseService purchaseService;

    @InjectMocks
    private PurchaseController purchaseController;

    // ---------- getById ----------

    @Test
    void getById_shouldReturn200WithPurchase_whenPurchaseExists() {
        // Arrange
        when(purchaseService.getById(PURCHASE_ID)).thenReturn(PURCHASE_RESPONSE);

        // Act
        ResponseEntity<PurchaseResponse> response = purchaseController.getById(PURCHASE_ID);

        // Assert
        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(response.getBody()).isEqualTo(PURCHASE_RESPONSE);
    }

    @Test
    void getById_shouldThrowException_whenPurchaseDoesNotExist() {
        // Arrange
        when(purchaseService.getById(PURCHASE_ID)).thenThrow(new PurchaseNotFoundException(PURCHASE_ID));

        // Act & Assert
        assertThatThrownBy(() -> purchaseController.getById(PURCHASE_ID))
                .isInstanceOf(PurchaseNotFoundException.class);
    }

    // ---------- getAll ----------

    @Test
    void getAll_shouldReturn200WithPage() {
        // Arrange
        Pageable pageable = PageRequest.of(0, 10);
        Page<PurchaseResponse> page = new PageImpl<>(List.of(PURCHASE_RESPONSE), pageable, 1);
        when(purchaseService.getAll(pageable)).thenReturn(page);

        // Act
        ResponseEntity<Page<PurchaseResponse>> response = purchaseController.getAll(pageable);

        // Assert
        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(response.getBody()).isEqualTo(page);
    }

    // ---------- getByUser ----------

    @Test
    void getByUser_shouldReturn200WithPage_whenUserExists() {
        // Arrange
        Pageable pageable = PageRequest.of(0, 10);
        Page<PurchaseResponse> page = new PageImpl<>(List.of(PURCHASE_RESPONSE), pageable, 1);
        when(purchaseService.getByUser(USER_ID, pageable)).thenReturn(page);

        // Act
        ResponseEntity<Page<PurchaseResponse>> response = purchaseController.getByUser(USER_ID, pageable);

        // Assert
        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(response.getBody()).isEqualTo(page);
    }

    @Test
    void getByUser_shouldThrowException_whenUserDoesNotExist() {
        // Arrange
        Pageable pageable = PageRequest.of(0, 10);
        when(purchaseService.getByUser(USER_ID, pageable)).thenThrow(new UserNotFoundException(USER_ID));

        // Act & Assert
        assertThatThrownBy(() -> purchaseController.getByUser(USER_ID, pageable))
                .isInstanceOf(UserNotFoundException.class);
    }

    // ---------- updateStatus ----------

    @Test
    void updateStatus_shouldReturn200WithPurchase_whenPaymentIsRequested() {
        // Arrange
        UpdatePurchaseStatusRequest request = new UpdatePurchaseStatusRequest(true, null, null);
        when(purchaseService.updateStatus(PURCHASE_ID, request)).thenReturn(PURCHASE_RESPONSE);

        // Act
        ResponseEntity<PurchaseResponse> response = purchaseController.updateStatus(PURCHASE_ID, request);

        // Assert
        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(response.getBody()).isEqualTo(PURCHASE_RESPONSE);
    }

    @Test
    void updateStatus_shouldThrowException_whenStockIsInsufficient() {
        // Arrange
        UpdatePurchaseStatusRequest request = new UpdatePurchaseStatusRequest(true, null, null);
        when(purchaseService.updateStatus(PURCHASE_ID, request))
                .thenThrow(new InsufficientStockException(EDITION_ID, LINE_QUANTITY, 0));

        // Act & Assert
        assertThatThrownBy(() -> purchaseController.updateStatus(PURCHASE_ID, request))
                .isInstanceOf(InsufficientStockException.class);
    }

    @Test
    void updateStatus_shouldThrowException_whenDeliveryIsRequestedForUnpaidPurchase() {
        // Arrange
        UpdatePurchaseStatusRequest request = new UpdatePurchaseStatusRequest(null, true, null);
        when(purchaseService.updateStatus(PURCHASE_ID, request)).thenThrow(new PurchaseNotPaidException(PURCHASE_ID));

        // Act & Assert
        assertThatThrownBy(() -> purchaseController.updateStatus(PURCHASE_ID, request))
                .isInstanceOf(PurchaseNotPaidException.class);
    }
}
