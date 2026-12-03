package com.gamesup.category;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.gamesup.category.dto.CategoryResponse;
import com.gamesup.category.dto.CreateCategoryRequest;
import com.gamesup.category.dto.UpdateCategoryRequest;
import com.gamesup.category.exception.CategoryHasGamesException;
import com.gamesup.category.exception.CategoryNameAlreadyUsedException;
import com.gamesup.category.exception.CategoryNotFoundException;
import com.gamesup.game.GameRepository;

@Service
public class CategoryService {

    private final CategoryRepository categoryRepository;
    private final CategoryMapper categoryMapper;
    // Repository rather than GameService: GameService already depends on this service
    private final GameRepository gameRepository;

    public CategoryService(CategoryRepository categoryRepository, CategoryMapper categoryMapper,
            GameRepository gameRepository) {
        this.categoryRepository = categoryRepository;
        this.categoryMapper = categoryMapper;
        this.gameRepository = gameRepository;
    }

    @Transactional
    public CategoryResponse create(CreateCategoryRequest request) {
        ensureNameAvailable(request.name());
        Category category = categoryMapper.toEntity(request);
        // Flush now so that @CreationTimestamp/@UpdateTimestamp are filled in the response
        return categoryMapper.toResponse(categoryRepository.saveAndFlush(category));
    }

    @Transactional(readOnly = true)
    public CategoryResponse getById(String id) {
        return categoryMapper.toResponse(findCategoryOrThrow(id));
    }

    @Transactional(readOnly = true)
    public Page<CategoryResponse> getAll(Pageable pageable) {
        return categoryRepository.findAll(pageable).map(categoryMapper::toResponse);
    }

    @Transactional
    public CategoryResponse update(String id, UpdateCategoryRequest request) {
        Category category = findCategoryOrThrow(id);
        if (request.name() != null && !request.name().equals(category.getName())) {
            ensureNameAvailable(request.name());
        }
        categoryMapper.updateEntity(category, request);
        // Managed entity: dirty checking writes the changes, flush so updatedAt is in the response
        categoryRepository.flush();
        return categoryMapper.toResponse(category);
    }

    /**
     * @throws CategoryHasGamesException if games still belong to the category
     *         (games.category_id has no ON DELETE CASCADE)
     */
    @Transactional
    public void delete(String id) {
        Category category = findCategoryOrThrow(id);
        if (gameRepository.existsByCategoryId(id)) {
            throw new CategoryHasGamesException(id);
        }
        categoryRepository.delete(category);
    }

    /** Loads the entity for other services (e.g. GameService); never returned by the API. */
    @Transactional(readOnly = true)
    public Category findCategoryOrThrow(String id) {
        return categoryRepository.findById(id)
                .orElseThrow(() -> new CategoryNotFoundException(id));
    }

    private void ensureNameAvailable(String name) {
        if (categoryRepository.existsByName(name)) {
            throw new CategoryNameAlreadyUsedException(name);
        }
    }
}
