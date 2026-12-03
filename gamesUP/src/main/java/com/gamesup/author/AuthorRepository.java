package com.gamesup.author;

import java.util.List;

import org.springframework.data.jpa.repository.JpaRepository;

public interface AuthorRepository extends JpaRepository<Author, String> {

    List<Author> findByGamesId(String gameId);
}
