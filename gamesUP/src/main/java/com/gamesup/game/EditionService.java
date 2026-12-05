package com.gamesup.game;

import java.util.List;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.gamesup.purchase.PurchaseLineRepository;
import com.gamesup.game.dto.CreateEditionRequest;
import com.gamesup.game.dto.EditionResponse;
import com.gamesup.game.dto.UpdateEditionRequest;
import com.gamesup.game.exception.EanAlreadyUsedException;
import com.gamesup.game.exception.EditionHasOrdersException;
import com.gamesup.game.exception.EditionNotFoundException;
import com.gamesup.publisher.Publisher;
import com.gamesup.publisher.PublisherService;

@Service
public class EditionService {

    private final EditionRepository editionRepository;
    private final EditionMapper editionMapper;
    private final GameService gameService;
    private final PublisherService publisherService;
    private final PurchaseLineRepository purchaseLineRepository;

    public EditionService(EditionRepository editionRepository, EditionMapper editionMapper,
            GameService gameService, PublisherService publisherService,
            PurchaseLineRepository purchaseLineRepository) {
        this.editionRepository = editionRepository;
        this.editionMapper = editionMapper;
        this.gameService = gameService;
        this.publisherService = publisherService;
        this.purchaseLineRepository = purchaseLineRepository;
    }

    @Transactional
    public EditionResponse create(String gameId, CreateEditionRequest request) {
        Game game = gameService.findGameOrThrow(gameId);
        Publisher publisher = publisherService.findPublisherOrThrow(request.publisherId());
        ensureEanAvailable(request.ean());
        Edition edition = editionMapper.toEntity(request, game, publisher);
        // Flush now so that @CreationTimestamp/@UpdateTimestamp are filled in the response
        return editionMapper.toResponse(editionRepository.saveAndFlush(edition));
    }

    @Transactional(readOnly = true)
    public EditionResponse getById(String id) {
        return editionMapper.toResponse(findEditionOrThrow(id));
    }

    /** Not paginated: a game only has a few editions. */
    @Transactional(readOnly = true)
    public List<EditionResponse> getByGame(String gameId) {
        gameService.findGameOrThrow(gameId);
        return editionRepository.findByGameId(gameId).stream()
                .map(editionMapper::toResponse)
                .toList();
    }

    @Transactional(readOnly = true)
    public Page<EditionResponse> getByPublisher(String publisherId, Pageable pageable) {
        publisherService.findPublisherOrThrow(publisherId);
        return editionRepository.findByPublisherId(publisherId, pageable).map(editionMapper::toResponse);
    }

    @Transactional
    public EditionResponse update(String id, UpdateEditionRequest request) {
        Edition edition = findEditionOrThrow(id);
        if (request.ean() != null && !request.ean().equals(edition.getEan())) {
            ensureEanAvailable(request.ean());
        }
        Publisher publisher = request.publisherId() != null
                ? publisherService.findPublisherOrThrow(request.publisherId())
                : null;
        editionMapper.updateEntity(edition, request, publisher);
        // Managed entity: dirty checking writes the changes, flush so updatedAt is in the response
        editionRepository.flush();
        return editionMapper.toResponse(edition);
    }

    /**
     * Its stock is removed by the database (ON DELETE CASCADE).
     *
     * @throws EditionHasOrdersException if the edition is in a purchase:
     *         the order history must be kept
     */
    @Transactional
    public void delete(String id) {
        Edition edition = findEditionOrThrow(id);
        if (purchaseLineRepository.existsByEditionId(id)) {
            throw new EditionHasOrdersException(id);
        }
        editionRepository.delete(edition);
    }

    /** Loads the entity for other services (e.g. StockService); never returned by the API. */
    @Transactional(readOnly = true)
    public Edition findEditionOrThrow(String id) {
        return editionRepository.findById(id)
                .orElseThrow(() -> new EditionNotFoundException(id));
    }

    private void ensureEanAvailable(String ean) {
        if (editionRepository.existsByEan(ean)) {
            throw new EanAlreadyUsedException(ean);
        }
    }
}
