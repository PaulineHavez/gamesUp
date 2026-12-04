package com.gamesup.publisher;

import static com.gamesup.common.TestDataFactory.FIXED_DATE;
import static com.gamesup.common.TestDataFactory.PUBLISHER_ID;
import static com.gamesup.common.TestDataFactory.PUBLISHER_NAME;
import static com.gamesup.common.TestDataFactory.PUBLISHER_SIRET_NUMBER;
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
import com.gamesup.publisher.dto.CreatePublisherRequest;
import com.gamesup.publisher.dto.PublisherResponse;
import com.gamesup.publisher.dto.UpdatePublisherRequest;
import com.gamesup.publisher.exception.PublisherHasEditionsException;
import com.gamesup.publisher.exception.PublisherNotFoundException;
import com.gamesup.publisher.exception.SiretNumberAlreadyUsedException;

@ExtendWith(MockitoExtension.class)
class PublisherControllerTest {

    private static final PublisherResponse PUBLISHER_RESPONSE =
            new PublisherResponse(PUBLISHER_ID, PUBLISHER_NAME, PUBLISHER_SIRET_NUMBER, FIXED_DATE, FIXED_DATE);

    @Mock
    private PublisherService publisherService;

    @InjectMocks
    private PublisherController publisherController;

    @AfterEach
    void tearDown() {
        CurrentHttpRequest.clear();
    }

    // ---------- create ----------

    @Test
    void create_shouldReturn201WithLocation_whenNameAndSiretAreAvailable() {
        // Arrange
        CurrentHttpRequest.set("POST", "/api/publishers");
        CreatePublisherRequest request = new CreatePublisherRequest(PUBLISHER_NAME, PUBLISHER_SIRET_NUMBER);
        when(publisherService.create(request)).thenReturn(PUBLISHER_RESPONSE);

        // Act
        ResponseEntity<PublisherResponse> response = publisherController.create(request);

        // Assert
        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.CREATED);
        assertThat(response.getHeaders().getLocation())
                .isEqualTo(URI.create("http://localhost/api/publishers/" + PUBLISHER_ID));
        assertThat(response.getBody()).isEqualTo(PUBLISHER_RESPONSE);
    }

    @Test
    void create_shouldThrowException_whenSiretNumberIsAlreadyUsed() {
        // Arrange
        CreatePublisherRequest request = new CreatePublisherRequest(PUBLISHER_NAME, PUBLISHER_SIRET_NUMBER);
        when(publisherService.create(request)).thenThrow(new SiretNumberAlreadyUsedException(PUBLISHER_SIRET_NUMBER));

        // Act & Assert
        assertThatThrownBy(() -> publisherController.create(request))
                .isInstanceOf(SiretNumberAlreadyUsedException.class);
    }

    // ---------- getById ----------

    @Test
    void getById_shouldReturn200WithPublisher_whenPublisherExists() {
        // Arrange
        when(publisherService.getById(PUBLISHER_ID)).thenReturn(PUBLISHER_RESPONSE);

        // Act
        ResponseEntity<PublisherResponse> response = publisherController.getById(PUBLISHER_ID);

        // Assert
        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(response.getBody()).isEqualTo(PUBLISHER_RESPONSE);
    }

    @Test
    void getById_shouldThrowException_whenPublisherDoesNotExist() {
        // Arrange
        when(publisherService.getById(PUBLISHER_ID)).thenThrow(new PublisherNotFoundException(PUBLISHER_ID));

        // Act & Assert
        assertThatThrownBy(() -> publisherController.getById(PUBLISHER_ID))
                .isInstanceOf(PublisherNotFoundException.class);
    }

    // ---------- getAll ----------

    @Test
    void getAll_shouldReturn200WithPage() {
        // Arrange
        Pageable pageable = PageRequest.of(0, 10);
        Page<PublisherResponse> page = new PageImpl<>(List.of(PUBLISHER_RESPONSE), pageable, 1);
        when(publisherService.getAll(pageable)).thenReturn(page);

        // Act
        ResponseEntity<Page<PublisherResponse>> response = publisherController.getAll(pageable);

        // Assert
        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(response.getBody()).isEqualTo(page);
    }

    // ---------- update ----------

    @Test
    void update_shouldReturn200WithPublisher_whenPublisherExists() {
        // Arrange
        UpdatePublisherRequest request = new UpdatePublisherRequest("Asmodee Group", null);
        when(publisherService.update(PUBLISHER_ID, request)).thenReturn(PUBLISHER_RESPONSE);

        // Act
        ResponseEntity<PublisherResponse> response = publisherController.update(PUBLISHER_ID, request);

        // Assert
        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(response.getBody()).isEqualTo(PUBLISHER_RESPONSE);
    }

    @Test
    void update_shouldThrowException_whenPublisherDoesNotExist() {
        // Arrange
        UpdatePublisherRequest request = new UpdatePublisherRequest("Asmodee Group", null);
        when(publisherService.update(PUBLISHER_ID, request)).thenThrow(new PublisherNotFoundException(PUBLISHER_ID));

        // Act & Assert
        assertThatThrownBy(() -> publisherController.update(PUBLISHER_ID, request))
                .isInstanceOf(PublisherNotFoundException.class);
    }

    // ---------- delete ----------

    @Test
    void delete_shouldReturn204_whenPublisherHasNoEdition() {
        // Act
        ResponseEntity<Void> response = publisherController.delete(PUBLISHER_ID);

        // Assert
        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.NO_CONTENT);
        verify(publisherService).delete(PUBLISHER_ID);
    }

    @Test
    void delete_shouldThrowException_whenPublisherHasEditions() {
        // Arrange
        doThrow(new PublisherHasEditionsException(PUBLISHER_ID)).when(publisherService).delete(PUBLISHER_ID);

        // Act & Assert
        assertThatThrownBy(() -> publisherController.delete(PUBLISHER_ID))
                .isInstanceOf(PublisherHasEditionsException.class);
    }
}
