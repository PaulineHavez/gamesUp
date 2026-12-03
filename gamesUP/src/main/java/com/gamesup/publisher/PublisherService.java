package com.gamesup.publisher;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.gamesup.game.EditionRepository;
import com.gamesup.publisher.dto.CreatePublisherRequest;
import com.gamesup.publisher.dto.PublisherResponse;
import com.gamesup.publisher.dto.UpdatePublisherRequest;
import com.gamesup.publisher.exception.PublisherHasEditionsException;
import com.gamesup.publisher.exception.PublisherNameAlreadyUsedException;
import com.gamesup.publisher.exception.PublisherNotFoundException;
import com.gamesup.publisher.exception.SiretNumberAlreadyUsedException;

@Service
public class PublisherService {

    private final PublisherRepository publisherRepository;
    private final PublisherMapper publisherMapper;
    // Repository rather than EditionService: EditionService already depends on this service
    private final EditionRepository editionRepository;

    public PublisherService(PublisherRepository publisherRepository, PublisherMapper publisherMapper,
            EditionRepository editionRepository) {
        this.publisherRepository = publisherRepository;
        this.publisherMapper = publisherMapper;
        this.editionRepository = editionRepository;
    }

    @Transactional
    public PublisherResponse create(CreatePublisherRequest request) {
        ensureNameAvailable(request.name());
        ensureSiretNumberAvailable(request.siretNumber());
        Publisher publisher = publisherMapper.toEntity(request);
        // Flush now so that @CreationTimestamp/@UpdateTimestamp are filled in the response
        return publisherMapper.toResponse(publisherRepository.saveAndFlush(publisher));
    }

    @Transactional(readOnly = true)
    public PublisherResponse getById(String id) {
        return publisherMapper.toResponse(findPublisherOrThrow(id));
    }

    @Transactional(readOnly = true)
    public Page<PublisherResponse> getAll(Pageable pageable) {
        return publisherRepository.findAll(pageable).map(publisherMapper::toResponse);
    }

    @Transactional
    public PublisherResponse update(String id, UpdatePublisherRequest request) {
        Publisher publisher = findPublisherOrThrow(id);
        if (request.name() != null && !request.name().equals(publisher.getName())) {
            ensureNameAvailable(request.name());
        }
        if (request.siretNumber() != null && !request.siretNumber().equals(publisher.getSiretNumber())) {
            ensureSiretNumberAvailable(request.siretNumber());
        }
        publisherMapper.updateEntity(publisher, request);
        // Managed entity: dirty checking writes the changes, flush so updatedAt is in the response
        publisherRepository.flush();
        return publisherMapper.toResponse(publisher);
    }

    /**
     * @throws PublisherHasEditionsException if editions still reference the publisher
     *         (editions.publisher_id has no ON DELETE CASCADE)
     */
    @Transactional
    public void delete(String id) {
        Publisher publisher = findPublisherOrThrow(id);
        if (editionRepository.existsByPublisherId(id)) {
            throw new PublisherHasEditionsException(id);
        }
        publisherRepository.delete(publisher);
    }

    /** Loads the entity for other services (e.g. EditionService); never returned by the API. */
    @Transactional(readOnly = true)
    public Publisher findPublisherOrThrow(String id) {
        return publisherRepository.findById(id)
                .orElseThrow(() -> new PublisherNotFoundException(id));
    }

    private void ensureNameAvailable(String name) {
        if (publisherRepository.existsByName(name)) {
            throw new PublisherNameAlreadyUsedException(name);
        }
    }

    private void ensureSiretNumberAvailable(String siretNumber) {
        if (publisherRepository.existsBySiretNumber(siretNumber)) {
            throw new SiretNumberAlreadyUsedException(siretNumber);
        }
    }
}
