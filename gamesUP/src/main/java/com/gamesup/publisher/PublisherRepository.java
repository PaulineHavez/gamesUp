package com.gamesup.publisher;

import org.springframework.data.jpa.repository.JpaRepository;

public interface PublisherRepository extends JpaRepository<Publisher, String> {

    boolean existsByName(String name);

    boolean existsBySiretNumber(String siretNumber);
}
