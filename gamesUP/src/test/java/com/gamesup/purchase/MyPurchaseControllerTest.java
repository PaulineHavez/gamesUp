package com.gamesup.purchase;

import static com.gamesup.common.TestDataFactory.PURCHASE_ID;
import static com.gamesup.common.TestDataFactory.EDITION_ID;
import static com.gamesup.common.TestDataFactory.EDITION_PRICE;
import static com.gamesup.common.TestDataFactory.FIXED_DATE;
import static com.gamesup.common.TestDataFactory.LINE_ID;
import static com.gamesup.common.TestDataFactory.LINE_QUANTITY;
import static com.gamesup.common.TestDataFactory.OTHER_USER_ID;
import static com.gamesup.common.TestDataFactory.USER_ID;
import static com.gamesup.common.TestDataFactory.createJwt;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.math.BigDecimal;
import java.net.URI;
import java.util.List;

import org.junit.jupiter.api.AfterEach;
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

import com.gamesup.purchase.dto.PurchaseLineRequest;
import com.gamesup.purchase.dto.PurchaseLineResponse;
import com.gamesup.purchase.dto.PurchaseResponse;
import com.gamesup.purchase.dto.CreatePurchaseRequest;
import com.gamesup.purchase.dto.UpdatePurchaseLineRequest;
import com.gamesup.purchase.exception.PurchaseAlreadyPaidException;
import com.gamesup.purchase.exception.PurchaseLineNotFoundException;
import com.gamesup.purchase.exception.PurchaseMustHaveLinesException;
import com.gamesup.purchase.exception.PurchaseNotFoundException;
import com.gamesup.common.CurrentHttpRequest;
import com.gamesup.game.exception.EditionNotFoundException;

@ExtendWith(MockitoExtension.class)
class MyPurchaseControllerTest {

    private static final BigDecimal LINE_TOTAL = EDITION_PRICE.multiply(BigDecimal.valueOf(LINE_QUANTITY));
    private static final PurchaseLineResponse LINE_RESPONSE = new PurchaseLineResponse(LINE_ID, EDITION_ID,
            LINE_QUANTITY, EDITION_PRICE, LINE_TOTAL, FIXED_DATE, FIXED_DATE);
    private static final PurchaseResponse PURCHASE_RESPONSE = new PurchaseResponse(PURCHASE_ID, USER_ID, false, false,
            false, List.of(LINE_RESPONSE), LINE_TOTAL, FIXED_DATE, FIXED_DATE);
    private static final PurchaseLineRequest LINE_REQUEST = new PurchaseLineRequest(EDITION_ID, LINE_QUANTITY);

    @Mock
    private PurchaseService purchaseService;

    @InjectMocks
    private MyPurchaseController myPurchaseController;

    @AfterEach
    void tearDown() {
        CurrentHttpRequest.clear();
    }

    // ---------- create ----------

    @Test
    void create_shouldCreatePurchaseForTokenUserAndReturn201_whenEditionsExist() {
        // Arrange
        CurrentHttpRequest.set("POST", "/api/me/purchases");
        CreatePurchaseRequest request = new CreatePurchaseRequest(List.of(LINE_REQUEST));
        when(purchaseService.create(USER_ID, request)).thenReturn(PURCHASE_RESPONSE);

        // Act
        ResponseEntity<PurchaseResponse> response = myPurchaseController.create(createJwt(USER_ID), request);

        // Assert
        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.CREATED);
        assertThat(response.getHeaders().getLocation())
                .isEqualTo(URI.create("http://localhost/api/me/purchases/" + PURCHASE_ID));
        assertThat(response.getBody()).isEqualTo(PURCHASE_RESPONSE);
    }

    @Test
    void create_shouldThrowException_whenEditionDoesNotExist() {
        // Arrange
        CreatePurchaseRequest request = new CreatePurchaseRequest(List.of(LINE_REQUEST));
        when(purchaseService.create(USER_ID, request)).thenThrow(new EditionNotFoundException(EDITION_ID));

        // Act & Assert
        assertThatThrownBy(() -> myPurchaseController.create(createJwt(USER_ID), request))
                .isInstanceOf(EditionNotFoundException.class);
    }

    // ---------- getAll ----------

    @Test
    void getAll_shouldReturn200WithPurchasesOfTokenUser() {
        // Arrange
        Pageable pageable = PageRequest.of(0, 10);
        Page<PurchaseResponse> page = new PageImpl<>(List.of(PURCHASE_RESPONSE), pageable, 1);
        when(purchaseService.getByUser(USER_ID, pageable)).thenReturn(page);

        // Act
        ResponseEntity<Page<PurchaseResponse>> response = myPurchaseController.getAll(createJwt(USER_ID), pageable);

        // Assert
        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(response.getBody()).isEqualTo(page);
    }

    // ---------- getById ----------

    @Test
    void getById_shouldReturn200WithPurchase_whenPurchaseBelongsToTokenUser() {
        // Arrange
        when(purchaseService.getByIdForUser(USER_ID, PURCHASE_ID)).thenReturn(PURCHASE_RESPONSE);

        // Act
        ResponseEntity<PurchaseResponse> response = myPurchaseController.getById(createJwt(USER_ID), PURCHASE_ID);

        // Assert
        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(response.getBody()).isEqualTo(PURCHASE_RESPONSE);
    }

    @Test
    void getById_shouldThrowException_whenPurchaseBelongsToAnotherUser() {
        // Arrange
        when(purchaseService.getByIdForUser(OTHER_USER_ID, PURCHASE_ID))
                .thenThrow(new PurchaseNotFoundException(PURCHASE_ID));

        // Act & Assert
        assertThatThrownBy(() -> myPurchaseController.getById(createJwt(OTHER_USER_ID), PURCHASE_ID))
                .isInstanceOf(PurchaseNotFoundException.class);
    }

    // ---------- addLine ----------

    @Test
    void addLine_shouldReturn201WithLineLocation_whenServiceAddsLine() {
        // Arrange
        CurrentHttpRequest.set("POST", "/api/me/purchases/" + PURCHASE_ID + "/lines");
        when(purchaseService.addLine(USER_ID, PURCHASE_ID, LINE_REQUEST)).thenReturn(LINE_RESPONSE);

        // Act
        ResponseEntity<PurchaseLineResponse> response =
                myPurchaseController.addLine(createJwt(USER_ID), PURCHASE_ID, LINE_REQUEST);

        // Assert
        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.CREATED);
        assertThat(response.getHeaders().getLocation())
                .isEqualTo(URI.create("http://localhost/api/me/purchases/" + PURCHASE_ID + "/lines/" + LINE_ID));
        assertThat(response.getBody()).isEqualTo(LINE_RESPONSE);
    }

    @Test
    void addLine_shouldPropagateException_whenServiceRejectsPaidPurchase() {
        // Arrange
        when(purchaseService.addLine(USER_ID, PURCHASE_ID, LINE_REQUEST))
                .thenThrow(new PurchaseAlreadyPaidException(PURCHASE_ID));

        // Act & Assert
        assertThatThrownBy(() -> myPurchaseController.addLine(createJwt(USER_ID), PURCHASE_ID, LINE_REQUEST))
                .isInstanceOf(PurchaseAlreadyPaidException.class);
    }

    @Test
    void addLine_shouldThrowException_whenPurchaseBelongsToAnotherUser() {
        // Arrange
        when(purchaseService.addLine(OTHER_USER_ID, PURCHASE_ID, LINE_REQUEST))
                .thenThrow(new PurchaseNotFoundException(PURCHASE_ID));

        // Act & Assert
        assertThatThrownBy(() -> myPurchaseController.addLine(createJwt(OTHER_USER_ID), PURCHASE_ID, LINE_REQUEST))
                .isInstanceOf(PurchaseNotFoundException.class);
    }

    // ---------- getLine ----------

    @Test
    void getLine_shouldReturn200WithLine_whenPurchaseBelongsToTokenUser() {
        // Arrange
        when(purchaseService.getLine(USER_ID, PURCHASE_ID, LINE_ID)).thenReturn(LINE_RESPONSE);

        // Act
        ResponseEntity<PurchaseLineResponse> response =
                myPurchaseController.getLine(createJwt(USER_ID), PURCHASE_ID, LINE_ID);

        // Assert
        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(response.getBody()).isEqualTo(LINE_RESPONSE);
    }

    @Test
    void getLine_shouldThrowException_whenLineIsNotInPurchase() {
        // Arrange
        when(purchaseService.getLine(USER_ID, PURCHASE_ID, "unknown-line"))
                .thenThrow(new PurchaseLineNotFoundException(PURCHASE_ID, "unknown-line"));

        // Act & Assert
        assertThatThrownBy(() -> myPurchaseController.getLine(createJwt(USER_ID), PURCHASE_ID, "unknown-line"))
                .isInstanceOf(PurchaseLineNotFoundException.class);
    }

    // ---------- changeLineQuantity ----------

    @Test
    void changeLineQuantity_shouldReturn200WithLine_whenPurchaseIsNotPaid() {
        // Arrange
        UpdatePurchaseLineRequest request = new UpdatePurchaseLineRequest(5);
        when(purchaseService.changeLineQuantity(USER_ID, PURCHASE_ID, LINE_ID, request)).thenReturn(LINE_RESPONSE);

        // Act
        ResponseEntity<PurchaseLineResponse> response =
                myPurchaseController.changeLineQuantity(createJwt(USER_ID), PURCHASE_ID, LINE_ID, request);

        // Assert
        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(response.getBody()).isEqualTo(LINE_RESPONSE);
    }

    @Test
    void changeLineQuantity_shouldThrowException_whenPurchaseIsPaid() {
        // Arrange
        UpdatePurchaseLineRequest request = new UpdatePurchaseLineRequest(5);
        when(purchaseService.changeLineQuantity(USER_ID, PURCHASE_ID, LINE_ID, request))
                .thenThrow(new PurchaseAlreadyPaidException(PURCHASE_ID));

        // Act & Assert
        assertThatThrownBy(() -> myPurchaseController.changeLineQuantity(createJwt(USER_ID), PURCHASE_ID, LINE_ID,
                request))
                .isInstanceOf(PurchaseAlreadyPaidException.class);
    }

    // ---------- removeLine ----------

    @Test
    void removeLine_shouldReturn204_whenPurchaseHasOtherLines() {
        // Act
        ResponseEntity<Void> response = myPurchaseController.removeLine(createJwt(USER_ID), PURCHASE_ID, LINE_ID);

        // Assert
        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.NO_CONTENT);
        verify(purchaseService).removeLine(USER_ID, PURCHASE_ID, LINE_ID);
    }

    @Test
    void removeLine_shouldThrowException_whenItIsTheLastLine() {
        // Arrange
        doThrow(new PurchaseMustHaveLinesException(PURCHASE_ID))
                .when(purchaseService).removeLine(USER_ID, PURCHASE_ID, LINE_ID);

        // Act & Assert
        assertThatThrownBy(() -> myPurchaseController.removeLine(createJwt(USER_ID), PURCHASE_ID, LINE_ID))
                .isInstanceOf(PurchaseMustHaveLinesException.class);
    }
}
