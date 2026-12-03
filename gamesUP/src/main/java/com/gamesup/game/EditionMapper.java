package com.gamesup.game;

import org.springframework.stereotype.Component;

import com.gamesup.game.dto.CreateEditionRequest;
import com.gamesup.game.dto.EditionResponse;
import com.gamesup.game.dto.UpdateEditionRequest;
import com.gamesup.publisher.Publisher;

@Component
public class EditionMapper {

    /** The game and publisher are loaded by EditionService. */
    public Edition toEntity(CreateEditionRequest request, Game game, Publisher publisher) {
        return new Edition(null, request.language(), request.price(), request.priceUnit(),
                request.ean(), game, publisher, null, null);
    }

    /**
     * Copies the non-null fields of a partial update onto the entity.
     * EAN uniqueness is checked by EditionService.
     *
     * @param publisher the new publisher, or null to keep the current one
     */
    public void updateEntity(Edition edition, UpdateEditionRequest request, Publisher publisher) {
        if (request.language() != null) {
            edition.setLanguage(request.language());
        }
        if (request.price() != null) {
            edition.setPrice(request.price());
        }
        if (request.priceUnit() != null) {
            edition.setPriceUnit(request.priceUnit());
        }
        if (request.ean() != null) {
            edition.setEan(request.ean());
        }
        if (publisher != null) {
            edition.setPublisher(publisher);
        }
    }

    /** Only reads the ids of the lazy relations: no extra query. */
    public EditionResponse toResponse(Edition edition) {
        return new EditionResponse(
                edition.getId(),
                edition.getLanguage(),
                edition.getPrice(),
                edition.getPriceUnit(),
                edition.getEan(),
                edition.getGame().getId(),
                edition.getPublisher().getId(),
                edition.getCreatedAt(),
                edition.getUpdatedAt());
    }
}
