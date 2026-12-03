package com.gamesup.publisher;

import org.springframework.stereotype.Component;

import com.gamesup.publisher.dto.CreatePublisherRequest;
import com.gamesup.publisher.dto.PublisherResponse;
import com.gamesup.publisher.dto.UpdatePublisherRequest;

@Component
public class PublisherMapper {

    public Publisher toEntity(CreatePublisherRequest request) {
        return new Publisher(null, request.name(), request.siretNumber(), null, null);
    }

    /**
     * Copies the non-null fields of a partial update onto the entity.
     * Name and siret number uniqueness are checked by PublisherService.
     */
    public void updateEntity(Publisher publisher, UpdatePublisherRequest request) {
        if (request.name() != null) {
            publisher.setName(request.name());
        }
        if (request.siretNumber() != null) {
            publisher.setSiretNumber(request.siretNumber());
        }
    }

    public PublisherResponse toResponse(Publisher publisher) {
        return new PublisherResponse(
                publisher.getId(),
                publisher.getName(),
                publisher.getSiretNumber(),
                publisher.getCreatedAt(),
                publisher.getUpdatedAt());
    }
}
