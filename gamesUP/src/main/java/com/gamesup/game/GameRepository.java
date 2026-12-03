package com.gamesup.game;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

public interface GameRepository extends JpaRepository<Game, String> {

    Page<Game> findByCategoryId(String categoryId, Pageable pageable);

    boolean existsByCategoryId(String categoryId);
}
