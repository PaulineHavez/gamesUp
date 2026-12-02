package com.gamesup;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.data.web.config.EnableSpringDataWebSupport;
import org.springframework.data.web.config.EnableSpringDataWebSupport.PageSerializationMode;

@SpringBootApplication
// Serialize Page<T> as a stable JSON structure (content + page metadata)
@EnableSpringDataWebSupport(pageSerializationMode = PageSerializationMode.VIA_DTO)
public class GamesUpApplication {

	public static void main(String[] args) {
		SpringApplication.run(GamesUpApplication.class, args);
	}

}
