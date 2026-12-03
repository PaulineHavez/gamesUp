package com.gamesup.game;

import java.util.List;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

public interface EditionRepository extends JpaRepository<Edition, String> {

    List<Edition> findByGameId(String gameId);

    /** Paginated: a publisher can have many editions. */
    Page<Edition> findByPublisherId(String publisherId, Pageable pageable);

    boolean existsByEan(String ean);

    boolean existsByPublisherId(String publisherId);
}
