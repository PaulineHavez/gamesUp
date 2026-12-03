package com.gamesup.publisher;

import java.net.URI;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.servlet.support.ServletUriComponentsBuilder;

import com.gamesup.publisher.dto.PublisherResponse;
import com.gamesup.publisher.dto.CreatePublisherRequest;
import com.gamesup.publisher.dto.UpdatePublisherRequest;

import jakarta.validation.Valid;

@RestController
@RequestMapping("/api/publishers")
public class PublisherController {

    private final PublisherService publisherService;

    public PublisherController(PublisherService publisherService) {
        this.publisherService = publisherService;
    }

    @PostMapping
    public ResponseEntity<PublisherResponse> create(@Valid @RequestBody CreatePublisherRequest request) {
        PublisherResponse response = publisherService.create(request);
        URI location = ServletUriComponentsBuilder.fromCurrentRequest()
                .path("/{id}")
                .buildAndExpand(response.id())
                .toUri();
        return ResponseEntity.created(location).body(response);
    }

    @GetMapping("/{id}")
    public ResponseEntity<PublisherResponse> getById(@PathVariable String id) {
        return ResponseEntity.ok(publisherService.getById(id));
    }

    @GetMapping
    public ResponseEntity<Page<PublisherResponse>> getAll(Pageable pageable) {
        return ResponseEntity.ok(publisherService.getAll(pageable));
    }

    @PutMapping("/{id}")
    public ResponseEntity<PublisherResponse> update(@PathVariable String id,
            @Valid @RequestBody UpdatePublisherRequest request) {
        return ResponseEntity.ok(publisherService.update(id, request));
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<Void> delete(@PathVariable String id) {
        publisherService.delete(id);
        return ResponseEntity.noContent().build();
    }
}
