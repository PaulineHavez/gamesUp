package com.gamesup.game;

import static com.gamesup.common.TestDataFactory.EDITION_EAN;
import static com.gamesup.common.TestDataFactory.EDITION_ID;
import static com.gamesup.common.TestDataFactory.EDITION_LANGUAGE;
import static com.gamesup.common.TestDataFactory.EDITION_PRICE;
import static com.gamesup.common.TestDataFactory.FIXED_DATE;
import static com.gamesup.common.TestDataFactory.GAME_ID;
import static com.gamesup.common.TestDataFactory.PUBLISHER_ID;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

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

import com.gamesup.common.CurrentHttpRequest;
import com.gamesup.game.dto.CreateEditionRequest;
import com.gamesup.game.dto.EditionResponse;
import com.gamesup.game.dto.UpdateEditionRequest;
import com.gamesup.game.exception.EanAlreadyUsedException;
import com.gamesup.game.exception.EditionHasOrdersException;
import com.gamesup.game.exception.EditionNotFoundException;
import com.gamesup.game.exception.GameNotFoundException;
import com.gamesup.publisher.exception.PublisherNotFoundException;

@ExtendWith(MockitoExtension.class)
class EditionControllerTest {

    private static final EditionResponse EDITION_RESPONSE = new EditionResponse(EDITION_ID, EDITION_LANGUAGE,
            EDITION_PRICE, PriceUnit.EUROS, EDITION_EAN, GAME_ID, PUBLISHER_ID, FIXED_DATE, FIXED_DATE);

    @Mock
    private EditionService editionService;

    @InjectMocks
    private EditionController editionController;

    @AfterEach
    void tearDown() {
        CurrentHttpRequest.clear();
    }

    /** Builds a valid creation request for the default publisher. */
    private static CreateEditionRequest createEditionRequest() {
        return new CreateEditionRequest(EDITION_LANGUAGE, EDITION_PRICE, PriceUnit.EUROS, EDITION_EAN, PUBLISHER_ID);
    }

    // ---------- create ----------

    @Test
    void create_shouldReturn201WithEditionLocation_whenGameAndPublisherExist() {
        // Arrange
        CurrentHttpRequest.set("POST", "/api/games/" + GAME_ID + "/editions");
        CreateEditionRequest request = createEditionRequest();
        when(editionService.create(GAME_ID, request)).thenReturn(EDITION_RESPONSE);

        // Act
        ResponseEntity<EditionResponse> response = editionController.create(GAME_ID, request);

        // Assert
        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.CREATED);
        // The edition is then addressed by /api/editions/{id}, not under its game
        assertThat(response.getHeaders().getLocation())
                .isEqualTo(URI.create("http://localhost/api/editions/" + EDITION_ID));
        assertThat(response.getBody()).isEqualTo(EDITION_RESPONSE);
    }

    @Test
    void create_shouldThrowException_whenGameDoesNotExist() {
        // Arrange
        CreateEditionRequest request = createEditionRequest();
        when(editionService.create(GAME_ID, request)).thenThrow(new GameNotFoundException(GAME_ID));

        // Act & Assert
        assertThatThrownBy(() -> editionController.create(GAME_ID, request))
                .isInstanceOf(GameNotFoundException.class);
    }

    @Test
    void create_shouldThrowException_whenEanIsAlreadyUsed() {
        // Arrange
        CreateEditionRequest request = createEditionRequest();
        when(editionService.create(GAME_ID, request)).thenThrow(new EanAlreadyUsedException(EDITION_EAN));

        // Act & Assert
        assertThatThrownBy(() -> editionController.create(GAME_ID, request))
                .isInstanceOf(EanAlreadyUsedException.class);
    }

    // ---------- getByGame ----------

    @Test
    void getByGame_shouldReturn200WithEditions_whenGameExists() {
        // Arrange
        when(editionService.getByGame(GAME_ID)).thenReturn(List.of(EDITION_RESPONSE));

        // Act
        ResponseEntity<List<EditionResponse>> response = editionController.getByGame(GAME_ID);

        // Assert
        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(response.getBody()).containsExactly(EDITION_RESPONSE);
    }

    @Test
    void getByGame_shouldThrowException_whenGameDoesNotExist() {
        // Arrange
        when(editionService.getByGame(GAME_ID)).thenThrow(new GameNotFoundException(GAME_ID));

        // Act & Assert
        assertThatThrownBy(() -> editionController.getByGame(GAME_ID))
                .isInstanceOf(GameNotFoundException.class);
    }

    // ---------- getByPublisher ----------

    @Test
    void getByPublisher_shouldReturn200WithPage_whenPublisherExists() {
        // Arrange
        Pageable pageable = PageRequest.of(0, 10);
        Page<EditionResponse> page = new PageImpl<>(List.of(EDITION_RESPONSE), pageable, 1);
        when(editionService.getByPublisher(PUBLISHER_ID, pageable)).thenReturn(page);

        // Act
        ResponseEntity<Page<EditionResponse>> response = editionController.getByPublisher(PUBLISHER_ID, pageable);

        // Assert
        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(response.getBody()).isEqualTo(page);
    }

    @Test
    void getByPublisher_shouldThrowException_whenPublisherDoesNotExist() {
        // Arrange
        Pageable pageable = PageRequest.of(0, 10);
        when(editionService.getByPublisher(PUBLISHER_ID, pageable))
                .thenThrow(new PublisherNotFoundException(PUBLISHER_ID));

        // Act & Assert
        assertThatThrownBy(() -> editionController.getByPublisher(PUBLISHER_ID, pageable))
                .isInstanceOf(PublisherNotFoundException.class);
    }

    // ---------- getById ----------

    @Test
    void getById_shouldReturn200WithEdition_whenEditionExists() {
        // Arrange
        when(editionService.getById(EDITION_ID)).thenReturn(EDITION_RESPONSE);

        // Act
        ResponseEntity<EditionResponse> response = editionController.getById(EDITION_ID);

        // Assert
        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(response.getBody()).isEqualTo(EDITION_RESPONSE);
    }

    @Test
    void getById_shouldThrowException_whenEditionDoesNotExist() {
        // Arrange
        when(editionService.getById(EDITION_ID)).thenThrow(new EditionNotFoundException(EDITION_ID));

        // Act & Assert
        assertThatThrownBy(() -> editionController.getById(EDITION_ID))
                .isInstanceOf(EditionNotFoundException.class);
    }

    // ---------- update ----------

    @Test
    void update_shouldReturn200WithEdition_whenEditionExists() {
        // Arrange
        UpdateEditionRequest request = new UpdateEditionRequest(null, EDITION_PRICE, null, null, null);
        when(editionService.update(EDITION_ID, request)).thenReturn(EDITION_RESPONSE);

        // Act
        ResponseEntity<EditionResponse> response = editionController.update(EDITION_ID, request);

        // Assert
        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(response.getBody()).isEqualTo(EDITION_RESPONSE);
    }

    @Test
    void update_shouldThrowException_whenEditionDoesNotExist() {
        // Arrange
        UpdateEditionRequest request = new UpdateEditionRequest(null, EDITION_PRICE, null, null, null);
        when(editionService.update(EDITION_ID, request)).thenThrow(new EditionNotFoundException(EDITION_ID));

        // Act & Assert
        assertThatThrownBy(() -> editionController.update(EDITION_ID, request))
                .isInstanceOf(EditionNotFoundException.class);
    }

    // ---------- delete ----------

    @Test
    void delete_shouldReturn204_whenEditionIsNotOrdered() {
        // Act
        ResponseEntity<Void> response = editionController.delete(EDITION_ID);

        // Assert
        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.NO_CONTENT);
        verify(editionService).delete(EDITION_ID);
    }

    @Test
    void delete_shouldThrowException_whenEditionIsOrdered() {
        // Arrange
        doThrow(new EditionHasOrdersException(EDITION_ID)).when(editionService).delete(EDITION_ID);

        // Act & Assert
        assertThatThrownBy(() -> editionController.delete(EDITION_ID))
                .isInstanceOf(EditionHasOrdersException.class);
    }
}
