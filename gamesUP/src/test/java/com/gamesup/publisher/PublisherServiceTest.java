package com.gamesup.publisher;

import static com.gamesup.common.TestDataFactory.FIXED_DATE;
import static com.gamesup.common.TestDataFactory.PUBLISHER_ID;
import static com.gamesup.common.TestDataFactory.PUBLISHER_NAME;
import static com.gamesup.common.TestDataFactory.PUBLISHER_SIRET_NUMBER;
import static com.gamesup.common.TestDataFactory.createPublisher;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.util.List;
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

import com.gamesup.game.EditionRepository;
import com.gamesup.publisher.dto.CreatePublisherRequest;
import com.gamesup.publisher.dto.PublisherResponse;
import com.gamesup.publisher.dto.UpdatePublisherRequest;
import com.gamesup.publisher.exception.PublisherHasEditionsException;
import com.gamesup.publisher.exception.PublisherNameAlreadyUsedException;
import com.gamesup.publisher.exception.PublisherNotFoundException;
import com.gamesup.publisher.exception.SiretNumberAlreadyUsedException;

@ExtendWith(MockitoExtension.class)
class PublisherServiceTest {

    @Mock
    private PublisherRepository publisherRepository;

    @Mock
    private EditionRepository editionRepository;

    // Real mapper: it has no dependency, so the tests also check the actual mapping
    private final PublisherMapper publisherMapper = new PublisherMapper();

    private PublisherService publisherService;

    @BeforeEach
    void setUp() {
        publisherService = new PublisherService(publisherRepository, publisherMapper, editionRepository);
    }

    // ---------- create ----------

    @Test
    void create_shouldSavePublisher_whenNameAndSiretNumberAreAvailable() {
        // Arrange
        CreatePublisherRequest request = new CreatePublisherRequest(PUBLISHER_NAME, PUBLISHER_SIRET_NUMBER);
        when(publisherRepository.existsByName(PUBLISHER_NAME)).thenReturn(false);
        when(publisherRepository.existsBySiretNumber(PUBLISHER_SIRET_NUMBER)).thenReturn(false);
        when(publisherRepository.saveAndFlush(any(Publisher.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));

        // Act
        PublisherResponse result = publisherService.create(request);

        // Assert
        ArgumentCaptor<Publisher> savedPublisher = ArgumentCaptor.forClass(Publisher.class);
        verify(publisherRepository).saveAndFlush(savedPublisher.capture());
        assertThat(savedPublisher.getValue().getName()).isEqualTo(PUBLISHER_NAME);
        assertThat(savedPublisher.getValue().getSiretNumber()).isEqualTo(PUBLISHER_SIRET_NUMBER);
        assertThat(result.name()).isEqualTo(PUBLISHER_NAME);
        assertThat(result.siretNumber()).isEqualTo(PUBLISHER_SIRET_NUMBER);
    }

    @Test
    void create_shouldThrowException_whenNameIsAlreadyUsed() {
        // Arrange
        CreatePublisherRequest request = new CreatePublisherRequest(PUBLISHER_NAME, PUBLISHER_SIRET_NUMBER);
        when(publisherRepository.existsByName(PUBLISHER_NAME)).thenReturn(true);

        // Act & Assert
        assertThatThrownBy(() -> publisherService.create(request))
                .isInstanceOf(PublisherNameAlreadyUsedException.class)
                .hasMessageContaining(PUBLISHER_NAME);
        verify(publisherRepository, never()).saveAndFlush(any());
    }

    @Test
    void create_shouldThrowException_whenSiretNumberIsAlreadyUsed() {
        // Arrange
        CreatePublisherRequest request = new CreatePublisherRequest(PUBLISHER_NAME, PUBLISHER_SIRET_NUMBER);
        when(publisherRepository.existsByName(PUBLISHER_NAME)).thenReturn(false);
        when(publisherRepository.existsBySiretNumber(PUBLISHER_SIRET_NUMBER)).thenReturn(true);

        // Act & Assert
        assertThatThrownBy(() -> publisherService.create(request))
                .isInstanceOf(SiretNumberAlreadyUsedException.class)
                .hasMessageContaining(PUBLISHER_SIRET_NUMBER);
        verify(publisherRepository, never()).saveAndFlush(any());
    }

    // ---------- getById ----------

    @Test
    void getById_shouldReturnPublisher_whenPublisherExists() {
        // Arrange
        when(publisherRepository.findById(PUBLISHER_ID)).thenReturn(Optional.of(createPublisher()));

        // Act
        PublisherResponse result = publisherService.getById(PUBLISHER_ID);

        // Assert
        assertThat(result).isEqualTo(
                new PublisherResponse(PUBLISHER_ID, PUBLISHER_NAME, PUBLISHER_SIRET_NUMBER, FIXED_DATE, FIXED_DATE));
    }

    @Test
    void getById_shouldThrowException_whenPublisherDoesNotExist() {
        // Arrange
        when(publisherRepository.findById(PUBLISHER_ID)).thenReturn(Optional.empty());

        // Act & Assert
        assertThatThrownBy(() -> publisherService.getById(PUBLISHER_ID))
                .isInstanceOf(PublisherNotFoundException.class)
                .hasMessageContaining(PUBLISHER_ID);
    }

    // ---------- getAll ----------

    @Test
    void getAll_shouldReturnPageOfResponses() {
        // Arrange
        Pageable pageable = PageRequest.of(0, 10);
        when(publisherRepository.findAll(pageable))
                .thenReturn(new PageImpl<>(List.of(createPublisher()), pageable, 1));

        // Act
        Page<PublisherResponse> result = publisherService.getAll(pageable);

        // Assert
        assertThat(result.getTotalElements()).isEqualTo(1);
        assertThat(result.getContent()).extracting(PublisherResponse::id).containsExactly(PUBLISHER_ID);
        assertThat(result.getContent()).extracting(PublisherResponse::name).containsExactly(PUBLISHER_NAME);
    }

    @Test
    void getAll_shouldReturnEmptyPage_whenNoPublisher() {
        // Arrange
        Pageable pageable = PageRequest.of(0, 10);
        when(publisherRepository.findAll(pageable)).thenReturn(Page.empty(pageable));

        // Act
        Page<PublisherResponse> result = publisherService.getAll(pageable);

        // Assert
        assertThat(result.getContent()).isEmpty();
        assertThat(result.getTotalElements()).isZero();
    }

    // ---------- update ----------

    @Test
    void update_shouldApplyChanges_whenNewNameAndSiretNumberAreAvailable() {
        // Arrange
        String newName = "Iello";
        String newSiretNumber = "98765432100034";
        UpdatePublisherRequest request = new UpdatePublisherRequest(newName, newSiretNumber);
        Publisher publisher = createPublisher();
        when(publisherRepository.findById(PUBLISHER_ID)).thenReturn(Optional.of(publisher));
        when(publisherRepository.existsByName(newName)).thenReturn(false);
        when(publisherRepository.existsBySiretNumber(newSiretNumber)).thenReturn(false);

        // Act
        PublisherResponse result = publisherService.update(PUBLISHER_ID, request);

        // Assert
        verify(publisherRepository).flush();
        assertThat(result.name()).isEqualTo(newName);
        assertThat(result.siretNumber()).isEqualTo(newSiretNumber);
    }

    @Test
    void update_shouldNotCheckUniqueness_whenValuesAreUnchanged() {
        // Arrange
        UpdatePublisherRequest request = new UpdatePublisherRequest(PUBLISHER_NAME, PUBLISHER_SIRET_NUMBER);
        Publisher publisher = createPublisher();
        when(publisherRepository.findById(PUBLISHER_ID)).thenReturn(Optional.of(publisher));

        // Act
        PublisherResponse result = publisherService.update(PUBLISHER_ID, request);

        // Assert
        verify(publisherRepository).flush();
        assertThat(result.name()).isEqualTo(PUBLISHER_NAME);
        assertThat(result.siretNumber()).isEqualTo(PUBLISHER_SIRET_NUMBER);
        verify(publisherRepository, never()).existsByName(anyString());
        verify(publisherRepository, never()).existsBySiretNumber(anyString());
    }

    @Test
    void update_shouldKeepCurrentValues_whenFieldsAreNull() {
        // Arrange
        UpdatePublisherRequest request = new UpdatePublisherRequest(null, null);
        Publisher publisher = createPublisher();
        when(publisherRepository.findById(PUBLISHER_ID)).thenReturn(Optional.of(publisher));

        // Act
        PublisherResponse result = publisherService.update(PUBLISHER_ID, request);

        // Assert
        verify(publisherRepository).flush();
        assertThat(result.name()).isEqualTo(PUBLISHER_NAME);
        assertThat(result.siretNumber()).isEqualTo(PUBLISHER_SIRET_NUMBER);
        verify(publisherRepository, never()).existsByName(anyString());
        verify(publisherRepository, never()).existsBySiretNumber(anyString());
    }

    @Test
    void update_shouldThrowException_whenNewNameIsAlreadyUsed() {
        // Arrange
        String takenName = "Iello";
        UpdatePublisherRequest request = new UpdatePublisherRequest(takenName, null);
        Publisher publisher = createPublisher();
        when(publisherRepository.findById(PUBLISHER_ID)).thenReturn(Optional.of(publisher));
        when(publisherRepository.existsByName(takenName)).thenReturn(true);

        // Act & Assert
        assertThatThrownBy(() -> publisherService.update(PUBLISHER_ID, request))
                .isInstanceOf(PublisherNameAlreadyUsedException.class)
                .hasMessageContaining(takenName);
        assertThat(publisher.getName()).isEqualTo(PUBLISHER_NAME);
        verify(publisherRepository, never()).flush();
    }

    @Test
    void update_shouldThrowException_whenNewSiretNumberIsAlreadyUsed() {
        // Arrange
        String takenSiretNumber = "98765432100034";
        UpdatePublisherRequest request = new UpdatePublisherRequest("Iello", takenSiretNumber);
        Publisher publisher = createPublisher();
        when(publisherRepository.findById(PUBLISHER_ID)).thenReturn(Optional.of(publisher));
        when(publisherRepository.existsByName("Iello")).thenReturn(false);
        when(publisherRepository.existsBySiretNumber(takenSiretNumber)).thenReturn(true);

        // Act & Assert
        assertThatThrownBy(() -> publisherService.update(PUBLISHER_ID, request))
                .isInstanceOf(SiretNumberAlreadyUsedException.class)
                .hasMessageContaining(takenSiretNumber);
        // Nothing is applied when one check fails, not even the valid new name
        assertThat(publisher.getName()).isEqualTo(PUBLISHER_NAME);
        assertThat(publisher.getSiretNumber()).isEqualTo(PUBLISHER_SIRET_NUMBER);
        verify(publisherRepository, never()).flush();
    }

    @Test
    void update_shouldThrowException_whenPublisherDoesNotExist() {
        // Arrange
        UpdatePublisherRequest request = new UpdatePublisherRequest("Iello", null);
        when(publisherRepository.findById(PUBLISHER_ID)).thenReturn(Optional.empty());

        // Act & Assert
        assertThatThrownBy(() -> publisherService.update(PUBLISHER_ID, request))
                .isInstanceOf(PublisherNotFoundException.class);
    }

    // ---------- delete ----------

    @Test
    void delete_shouldDeletePublisher_whenItHasNoEdition() {
        // Arrange
        Publisher publisher = createPublisher();
        when(publisherRepository.findById(PUBLISHER_ID)).thenReturn(Optional.of(publisher));
        when(editionRepository.existsByPublisherId(PUBLISHER_ID)).thenReturn(false);

        // Act
        publisherService.delete(PUBLISHER_ID);

        // Assert
        verify(publisherRepository).delete(publisher);
    }

    @Test
    void delete_shouldThrowException_whenPublisherHasEditions() {
        // Arrange
        when(publisherRepository.findById(PUBLISHER_ID)).thenReturn(Optional.of(createPublisher()));
        when(editionRepository.existsByPublisherId(PUBLISHER_ID)).thenReturn(true);

        // Act & Assert
        assertThatThrownBy(() -> publisherService.delete(PUBLISHER_ID))
                .isInstanceOf(PublisherHasEditionsException.class)
                .hasMessageContaining(PUBLISHER_ID);
        verify(publisherRepository, never()).delete(any(Publisher.class));
    }

    @Test
    void delete_shouldThrowException_whenPublisherDoesNotExist() {
        // Arrange
        when(publisherRepository.findById(PUBLISHER_ID)).thenReturn(Optional.empty());

        // Act & Assert
        assertThatThrownBy(() -> publisherService.delete(PUBLISHER_ID))
                .isInstanceOf(PublisherNotFoundException.class);
        verify(editionRepository, never()).existsByPublisherId(anyString());
        verify(publisherRepository, never()).delete(any(Publisher.class));
    }

    // ---------- findPublisherOrThrow ----------

    @Test
    void findPublisherOrThrow_shouldReturnEntity_whenPublisherExists() {
        // Arrange
        Publisher publisher = createPublisher();
        when(publisherRepository.findById(PUBLISHER_ID)).thenReturn(Optional.of(publisher));

        // Act
        Publisher result = publisherService.findPublisherOrThrow(PUBLISHER_ID);

        // Assert
        assertThat(result).isSameAs(publisher);
    }

    @Test
    void findPublisherOrThrow_shouldThrowException_whenPublisherDoesNotExist() {
        // Arrange
        when(publisherRepository.findById(PUBLISHER_ID)).thenReturn(Optional.empty());

        // Act & Assert
        assertThatThrownBy(() -> publisherService.findPublisherOrThrow(PUBLISHER_ID))
                .isInstanceOf(PublisherNotFoundException.class)
                .hasMessageContaining(PUBLISHER_ID);
    }
}
