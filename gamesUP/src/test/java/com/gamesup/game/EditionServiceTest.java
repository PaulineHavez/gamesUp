package com.gamesup.game;

import static com.gamesup.common.TestDataFactory.EDITION_EAN;
import static com.gamesup.common.TestDataFactory.EDITION_ID;
import static com.gamesup.common.TestDataFactory.EDITION_LANGUAGE;
import static com.gamesup.common.TestDataFactory.EDITION_PRICE;
import static com.gamesup.common.TestDataFactory.FIXED_DATE;
import static com.gamesup.common.TestDataFactory.GAME_ID;
import static com.gamesup.common.TestDataFactory.PUBLISHER_ID;
import static com.gamesup.common.TestDataFactory.createEdition;
import static com.gamesup.common.TestDataFactory.createGame;
import static com.gamesup.common.TestDataFactory.createPublisher;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import java.math.BigDecimal;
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

import com.gamesup.purchase.PurchaseLineRepository;
import com.gamesup.game.dto.CreateEditionRequest;
import com.gamesup.game.dto.EditionResponse;
import com.gamesup.game.dto.UpdateEditionRequest;
import com.gamesup.game.exception.EanAlreadyUsedException;
import com.gamesup.game.exception.EditionHasOrdersException;
import com.gamesup.game.exception.EditionNotFoundException;
import com.gamesup.game.exception.GameNotFoundException;
import com.gamesup.publisher.Publisher;
import com.gamesup.publisher.PublisherService;
import com.gamesup.publisher.exception.PublisherNotFoundException;

@ExtendWith(MockitoExtension.class)
class EditionServiceTest {

    @Mock
    private EditionRepository editionRepository;

    @Mock
    private GameService gameService;

    @Mock
    private PublisherService publisherService;

    @Mock
    private PurchaseLineRepository purchaseLineRepository;

    // Real mapper: it has no dependency, so the tests also check the actual mapping
    private final EditionMapper editionMapper = new EditionMapper();

    private EditionService editionService;

    @BeforeEach
    void setUp() {
        editionService = new EditionService(editionRepository, editionMapper, gameService,
                publisherService, purchaseLineRepository);
    }

    // ---------- create ----------

    @Test
    void create_shouldSaveEdition_whenGamePublisherAndEanAreValid() {
        // Arrange
        CreateEditionRequest request = new CreateEditionRequest(EDITION_LANGUAGE, EDITION_PRICE, PriceUnit.DOLLARS, EDITION_EAN, PUBLISHER_ID);
        Game game = createGame();
        Publisher publisher = createPublisher();
        when(gameService.findGameOrThrow(GAME_ID)).thenReturn(game);
        when(publisherService.findPublisherOrThrow(PUBLISHER_ID)).thenReturn(publisher);
        when(editionRepository.existsByEan(EDITION_EAN)).thenReturn(false);
        when(editionRepository.saveAndFlush(any(Edition.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));

        // Act
        EditionResponse result = editionService.create(GAME_ID, request);

        // Assert
        ArgumentCaptor<Edition> savedEdition = ArgumentCaptor.forClass(Edition.class);
        verify(editionRepository).saveAndFlush(savedEdition.capture());
        assertThat(savedEdition.getValue().getGame()).isSameAs(game);
        assertThat(savedEdition.getValue().getPublisher()).isSameAs(publisher);
        assertThat(result.language()).isEqualTo(EDITION_LANGUAGE);
        assertThat(result.price()).isEqualByComparingTo(EDITION_PRICE);
        assertThat(result.priceUnit()).isEqualTo(PriceUnit.DOLLARS);
        assertThat(result.ean()).isEqualTo(EDITION_EAN);
        assertThat(result.gameId()).isEqualTo(GAME_ID);
        assertThat(result.publisherId()).isEqualTo(PUBLISHER_ID);
    }

    @Test
    void create_shouldDefaultPriceUnitToEuros_whenPriceUnitIsNull() {
        // Arrange
        CreateEditionRequest request = new CreateEditionRequest(EDITION_LANGUAGE, EDITION_PRICE, null, EDITION_EAN, PUBLISHER_ID);
        when(gameService.findGameOrThrow(GAME_ID)).thenReturn(createGame());
        when(publisherService.findPublisherOrThrow(PUBLISHER_ID)).thenReturn(createPublisher());
        when(editionRepository.existsByEan(EDITION_EAN)).thenReturn(false);
        when(editionRepository.saveAndFlush(any(Edition.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));

        // Act
        EditionResponse result = editionService.create(GAME_ID, request);

        // Assert
        assertThat(result.priceUnit()).isEqualTo(PriceUnit.EUROS);
    }

    @Test
    void create_shouldThrowException_whenGameDoesNotExist() {
        // Arrange
        CreateEditionRequest request = new CreateEditionRequest(EDITION_LANGUAGE, EDITION_PRICE, null, EDITION_EAN, PUBLISHER_ID);
        when(gameService.findGameOrThrow(GAME_ID)).thenThrow(new GameNotFoundException(GAME_ID));

        // Act & Assert
        assertThatThrownBy(() -> editionService.create(GAME_ID, request))
                .isInstanceOf(GameNotFoundException.class);
        verifyNoInteractions(publisherService);
        verify(editionRepository, never()).saveAndFlush(any());
    }

    @Test
    void create_shouldThrowException_whenPublisherDoesNotExist() {
        // Arrange
        CreateEditionRequest request = new CreateEditionRequest(EDITION_LANGUAGE, EDITION_PRICE, null, EDITION_EAN, PUBLISHER_ID);
        when(gameService.findGameOrThrow(GAME_ID)).thenReturn(createGame());
        when(publisherService.findPublisherOrThrow(PUBLISHER_ID))
                .thenThrow(new PublisherNotFoundException(PUBLISHER_ID));

        // Act & Assert
        assertThatThrownBy(() -> editionService.create(GAME_ID, request))
                .isInstanceOf(PublisherNotFoundException.class);
        verify(editionRepository, never()).saveAndFlush(any());
    }

    @Test
    void create_shouldThrowException_whenEanIsAlreadyUsed() {
        // Arrange
        CreateEditionRequest request = new CreateEditionRequest(EDITION_LANGUAGE, EDITION_PRICE, null, EDITION_EAN, PUBLISHER_ID);
        when(gameService.findGameOrThrow(GAME_ID)).thenReturn(createGame());
        when(publisherService.findPublisherOrThrow(PUBLISHER_ID)).thenReturn(createPublisher());
        when(editionRepository.existsByEan(EDITION_EAN)).thenReturn(true);

        // Act & Assert
        assertThatThrownBy(() -> editionService.create(GAME_ID, request))
                .isInstanceOf(EanAlreadyUsedException.class)
                .hasMessageContaining(EDITION_EAN);
        verify(editionRepository, never()).saveAndFlush(any());
    }

    // ---------- getById ----------

    @Test
    void getById_shouldReturnEdition_whenEditionExists() {
        // Arrange
        when(editionRepository.findById(EDITION_ID)).thenReturn(Optional.of(createEdition()));

        // Act
        EditionResponse result = editionService.getById(EDITION_ID);

        // Assert
        assertThat(result).isEqualTo(new EditionResponse(EDITION_ID, EDITION_LANGUAGE, EDITION_PRICE, PriceUnit.EUROS, EDITION_EAN,
                GAME_ID, PUBLISHER_ID, FIXED_DATE, FIXED_DATE));
    }

    @Test
    void getById_shouldThrowException_whenEditionDoesNotExist() {
        // Arrange
        when(editionRepository.findById(EDITION_ID)).thenReturn(Optional.empty());

        // Act & Assert
        assertThatThrownBy(() -> editionService.getById(EDITION_ID))
                .isInstanceOf(EditionNotFoundException.class)
                .hasMessageContaining(EDITION_ID);
    }

    // ---------- getByGame ----------

    @Test
    void getByGame_shouldReturnEditionsOfGame_whenGameExists() {
        // Arrange
        when(gameService.findGameOrThrow(GAME_ID)).thenReturn(createGame());
        when(editionRepository.findByGameId(GAME_ID)).thenReturn(List.of(createEdition()));

        // Act
        List<EditionResponse> result = editionService.getByGame(GAME_ID);

        // Assert
        assertThat(result).extracting(EditionResponse::id).containsExactly(EDITION_ID);
        assertThat(result).extracting(EditionResponse::gameId).containsExactly(GAME_ID);
    }

    @Test
    void getByGame_shouldReturnEmptyList_whenGameHasNoEdition() {
        // Arrange
        when(gameService.findGameOrThrow(GAME_ID)).thenReturn(createGame());
        when(editionRepository.findByGameId(GAME_ID)).thenReturn(List.of());

        // Act
        List<EditionResponse> result = editionService.getByGame(GAME_ID);

        // Assert
        assertThat(result).isEmpty();
    }

    @Test
    void getByGame_shouldThrowException_whenGameDoesNotExist() {
        // Arrange
        when(gameService.findGameOrThrow(GAME_ID)).thenThrow(new GameNotFoundException(GAME_ID));

        // Act & Assert
        assertThatThrownBy(() -> editionService.getByGame(GAME_ID))
                .isInstanceOf(GameNotFoundException.class);
        verify(editionRepository, never()).findByGameId(anyString());
    }

    // ---------- getByPublisher ----------

    @Test
    void getByPublisher_shouldReturnEditionsOfPublisher_whenPublisherExists() {
        // Arrange
        Pageable pageable = PageRequest.of(0, 10);
        when(publisherService.findPublisherOrThrow(PUBLISHER_ID)).thenReturn(createPublisher());
        when(editionRepository.findByPublisherId(PUBLISHER_ID, pageable))
                .thenReturn(new PageImpl<>(List.of(createEdition()), pageable, 1));

        // Act
        Page<EditionResponse> result = editionService.getByPublisher(PUBLISHER_ID, pageable);

        // Assert
        assertThat(result.getTotalElements()).isEqualTo(1);
        assertThat(result.getContent()).extracting(EditionResponse::publisherId).containsExactly(PUBLISHER_ID);
    }

    @Test
    void getByPublisher_shouldReturnEmptyPage_whenPublisherHasNoEdition() {
        // Arrange
        Pageable pageable = PageRequest.of(0, 10);
        when(publisherService.findPublisherOrThrow(PUBLISHER_ID)).thenReturn(createPublisher());
        when(editionRepository.findByPublisherId(PUBLISHER_ID, pageable)).thenReturn(Page.empty(pageable));

        // Act
        Page<EditionResponse> result = editionService.getByPublisher(PUBLISHER_ID, pageable);

        // Assert
        assertThat(result.getContent()).isEmpty();
    }

    @Test
    void getByPublisher_shouldThrowException_whenPublisherDoesNotExist() {
        // Arrange
        Pageable pageable = PageRequest.of(0, 10);
        when(publisherService.findPublisherOrThrow(PUBLISHER_ID))
                .thenThrow(new PublisherNotFoundException(PUBLISHER_ID));

        // Act & Assert
        assertThatThrownBy(() -> editionService.getByPublisher(PUBLISHER_ID, pageable))
                .isInstanceOf(PublisherNotFoundException.class);
        verify(editionRepository, never()).findByPublisherId(anyString(), any(Pageable.class));
    }

    // ---------- update ----------

    @Test
    void update_shouldApplyAllChanges_whenNewEanAndPublisherAreValid() {
        // Arrange
        String newEan = "3558380077428";
        String newPublisherId = "publisher-2";
        Publisher newPublisher = new Publisher(newPublisherId, "Iello", "98765432100034", FIXED_DATE, FIXED_DATE);
        UpdateEditionRequest request = new UpdateEditionRequest("English", new BigDecimal("44.90"),
                PriceUnit.DOLLARS, newEan, newPublisherId);
        Edition edition = createEdition();
        when(editionRepository.findById(EDITION_ID)).thenReturn(Optional.of(edition));
        when(editionRepository.existsByEan(newEan)).thenReturn(false);
        when(publisherService.findPublisherOrThrow(newPublisherId)).thenReturn(newPublisher);

        // Act
        EditionResponse result = editionService.update(EDITION_ID, request);

        // Assert
        verify(editionRepository).flush();
        assertThat(result.language()).isEqualTo("English");
        assertThat(result.price()).isEqualByComparingTo("44.90");
        assertThat(result.priceUnit()).isEqualTo(PriceUnit.DOLLARS);
        assertThat(result.ean()).isEqualTo(newEan);
        assertThat(result.publisherId()).isEqualTo(newPublisherId);
        // The game of an edition never changes
        assertThat(result.gameId()).isEqualTo(GAME_ID);
    }

    @Test
    void update_shouldKeepCurrentValues_whenFieldsAreNull() {
        // Arrange
        UpdateEditionRequest request = new UpdateEditionRequest(null, null, null, null, null);
        Edition edition = createEdition();
        when(editionRepository.findById(EDITION_ID)).thenReturn(Optional.of(edition));

        // Act
        EditionResponse result = editionService.update(EDITION_ID, request);

        // Assert
        verify(editionRepository).flush();
        assertThat(result).isEqualTo(new EditionResponse(EDITION_ID, EDITION_LANGUAGE, EDITION_PRICE, PriceUnit.EUROS, EDITION_EAN,
                GAME_ID, PUBLISHER_ID, FIXED_DATE, FIXED_DATE));
        verify(editionRepository, never()).existsByEan(anyString());
        verifyNoInteractions(publisherService);
    }

    @Test
    void update_shouldNotCheckEan_whenEanIsUnchanged() {
        // Arrange
        UpdateEditionRequest request = new UpdateEditionRequest(null, null, null, EDITION_EAN, null);
        Edition edition = createEdition();
        when(editionRepository.findById(EDITION_ID)).thenReturn(Optional.of(edition));

        // Act
        EditionResponse result = editionService.update(EDITION_ID, request);

        // Assert
        verify(editionRepository).flush();
        assertThat(result.ean()).isEqualTo(EDITION_EAN);
        verify(editionRepository, never()).existsByEan(anyString());
    }

    @Test
    void update_shouldThrowException_whenNewEanIsAlreadyUsed() {
        // Arrange
        String takenEan = "3558380077428";
        UpdateEditionRequest request = new UpdateEditionRequest("English", null, null, takenEan, null);
        Edition edition = createEdition();
        when(editionRepository.findById(EDITION_ID)).thenReturn(Optional.of(edition));
        when(editionRepository.existsByEan(takenEan)).thenReturn(true);

        // Act & Assert
        assertThatThrownBy(() -> editionService.update(EDITION_ID, request))
                .isInstanceOf(EanAlreadyUsedException.class)
                .hasMessageContaining(takenEan);
        assertThat(edition.getEan()).isEqualTo(EDITION_EAN);
        assertThat(edition.getLanguage()).isEqualTo(EDITION_LANGUAGE);
        verify(editionRepository, never()).flush();
    }

    @Test
    void update_shouldThrowException_whenNewPublisherDoesNotExist() {
        // Arrange
        String unknownPublisherId = "unknown-publisher";
        UpdateEditionRequest request = new UpdateEditionRequest("English", null, null, null, unknownPublisherId);
        Edition edition = createEdition();
        when(editionRepository.findById(EDITION_ID)).thenReturn(Optional.of(edition));
        when(publisherService.findPublisherOrThrow(unknownPublisherId))
                .thenThrow(new PublisherNotFoundException(unknownPublisherId));

        // Act & Assert
        assertThatThrownBy(() -> editionService.update(EDITION_ID, request))
                .isInstanceOf(PublisherNotFoundException.class);
        assertThat(edition.getLanguage()).isEqualTo(EDITION_LANGUAGE);
        assertThat(edition.getPublisher().getId()).isEqualTo(PUBLISHER_ID);
        verify(editionRepository, never()).flush();
    }

    @Test
    void update_shouldThrowException_whenEditionDoesNotExist() {
        // Arrange
        UpdateEditionRequest request = new UpdateEditionRequest("English", null, null, null, null);
        when(editionRepository.findById(EDITION_ID)).thenReturn(Optional.empty());

        // Act & Assert
        assertThatThrownBy(() -> editionService.update(EDITION_ID, request))
                .isInstanceOf(EditionNotFoundException.class);
    }

    // ---------- delete ----------

    @Test
    void delete_shouldDeleteEdition_whenItIsNotOrdered() {
        // Arrange
        Edition edition = createEdition();
        when(editionRepository.findById(EDITION_ID)).thenReturn(Optional.of(edition));
        when(purchaseLineRepository.existsByEditionId(EDITION_ID)).thenReturn(false);

        // Act
        editionService.delete(EDITION_ID);

        // Assert
        verify(editionRepository).delete(edition);
    }

    @Test
    void delete_shouldThrowException_whenEditionIsOrdered() {
        // Arrange
        when(editionRepository.findById(EDITION_ID)).thenReturn(Optional.of(createEdition()));
        when(purchaseLineRepository.existsByEditionId(EDITION_ID)).thenReturn(true);

        // Act & Assert
        assertThatThrownBy(() -> editionService.delete(EDITION_ID))
                .isInstanceOf(EditionHasOrdersException.class)
                .hasMessageContaining(EDITION_ID);
        verify(editionRepository, never()).delete(any(Edition.class));
    }

    @Test
    void delete_shouldThrowException_whenEditionDoesNotExist() {
        // Arrange
        when(editionRepository.findById(EDITION_ID)).thenReturn(Optional.empty());

        // Act & Assert
        assertThatThrownBy(() -> editionService.delete(EDITION_ID))
                .isInstanceOf(EditionNotFoundException.class);
        verify(purchaseLineRepository, never()).existsByEditionId(anyString());
        verify(editionRepository, never()).delete(any(Edition.class));
    }

    // ---------- findEditionOrThrow ----------

    @Test
    void findEditionOrThrow_shouldReturnEntity_whenEditionExists() {
        // Arrange
        Edition edition = createEdition();
        when(editionRepository.findById(EDITION_ID)).thenReturn(Optional.of(edition));

        // Act
        Edition result = editionService.findEditionOrThrow(EDITION_ID);

        // Assert
        assertThat(result).isSameAs(edition);
    }

    @Test
    void findEditionOrThrow_shouldThrowException_whenEditionDoesNotExist() {
        // Arrange
        when(editionRepository.findById(EDITION_ID)).thenReturn(Optional.empty());

        // Act & Assert
        assertThatThrownBy(() -> editionService.findEditionOrThrow(EDITION_ID))
                .isInstanceOf(EditionNotFoundException.class)
                .hasMessageContaining(EDITION_ID);
    }
}
