package com.gamesup.game;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.gamesup.category.Category;
import com.gamesup.category.CategoryService;
import com.gamesup.purchase.PurchaseLineRepository;
import com.gamesup.game.dto.CreateGameRequest;
import com.gamesup.game.dto.GameResponse;
import com.gamesup.game.dto.UpdateGameRequest;
import com.gamesup.game.exception.GameHasOrdersException;
import com.gamesup.game.exception.GameNotFoundException;

@Service
public class GameService {

    private final GameRepository gameRepository;
    private final GameMapper gameMapper;
    private final CategoryService categoryService;
    private final PurchaseLineRepository purchaseLineRepository;

    public GameService(GameRepository gameRepository, GameMapper gameMapper,
            CategoryService categoryService, PurchaseLineRepository purchaseLineRepository) {
        this.gameRepository = gameRepository;
        this.gameMapper = gameMapper;
        this.categoryService = categoryService;
        this.purchaseLineRepository = purchaseLineRepository;
    }

    @Transactional
    public GameResponse create(CreateGameRequest request) {
        Category category = categoryService.findCategoryOrThrow(request.categoryId());
        Game game = gameMapper.toEntity(request, category);
        // Flush now so that @CreationTimestamp/@UpdateTimestamp are filled in the response
        return gameMapper.toResponse(gameRepository.saveAndFlush(game));
    }

    @Transactional(readOnly = true)
    public GameResponse getById(String id) {
        return gameMapper.toResponse(findGameOrThrow(id));
    }

    @Transactional(readOnly = true)
    public Page<GameResponse> getAll(Pageable pageable) {
        return gameRepository.findAll(pageable).map(gameMapper::toResponse);
    }

    @Transactional(readOnly = true)
    public Page<GameResponse> getByCategory(String categoryId, Pageable pageable) {
        // 404 for an unknown category instead of an empty page
        categoryService.findCategoryOrThrow(categoryId);
        return gameRepository.findByCategoryId(categoryId, pageable).map(gameMapper::toResponse);
    }

    @Transactional
    public GameResponse update(String id, UpdateGameRequest request) {
        Game game = findGameOrThrow(id);
        Category category = request.categoryId() != null
                ? categoryService.findCategoryOrThrow(request.categoryId())
                : null;
        gameMapper.updateEntity(game, request, category);
        // Managed entity: dirty checking writes the changes, flush so updatedAt is in the response
        gameRepository.flush();
        return gameMapper.toResponse(game);
    }

    /**
     * Its editions, their stock, its notes and its author links are removed by the
     * database (ON DELETE CASCADE).
     *
     * @throws GameHasOrdersException if one of its editions is in a purchase:
     *         the order history must be kept
     */
    @Transactional
    public void delete(String id) {
        Game game = findGameOrThrow(id);
        if (purchaseLineRepository.existsByEditionGameId(id)) {
            throw new GameHasOrdersException(id);
        }
        gameRepository.delete(game);
    }

    /** Loads the entity for other services (e.g. EditionService); never returned by the API. */
    @Transactional(readOnly = true)
    public Game findGameOrThrow(String id) {
        return gameRepository.findById(id)
                .orElseThrow(() -> new GameNotFoundException(id));
    }
}
