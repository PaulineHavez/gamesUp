package com.gamesup.publisher;

import static com.gamesup.IntegrationTestDataFactory.EDITION_EAN;
import static com.gamesup.IntegrationTestDataFactory.PUBLISHER_NAME;
import static com.gamesup.IntegrationTestDataFactory.PUBLISHER_SIRET_NUMBER;
import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.transaction.annotation.Transactional;

import com.gamesup.IntegrationTestDataFactory;
import com.gamesup.TestcontainersConfiguration;
import com.jayway.jsonpath.JsonPath;

/** Integration tests for the publishers: real controller, service, security and MySQL container. */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Import(TestcontainersConfiguration.class)
@Transactional // Roll back after each test: tests stay independent
class PublisherIntegrationTest {

    private static final String PUBLISHERS_URL = "/api/publishers";
    private static final String PUBLISHER_URL = "/api/publishers/{id}";

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private IntegrationTestDataFactory dataFactory;

    @Autowired
    private PublisherRepository publisherRepository;

    private String adminToken;

    @BeforeEach
    void setUp() {
        adminToken = dataFactory.bearerTokenFor(dataFactory.createAdmin());
    }

    /** Sends a creation request as admin with the given name and SIRET number. */
    private ResultActions performCreateAsAdmin(String name, String siretNumber) throws Exception {
        return mockMvc.perform(post(PUBLISHERS_URL)
                .header(HttpHeaders.AUTHORIZATION, adminToken)
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                        {"name": "%s", "siretNumber": "%s"}
                        """.formatted(name, siretNumber)));
    }

    // ---------- create ----------

    @Test
    void create_shouldReturn201AndSavePublisher_whenNameAndSiretAreNew() throws Exception {
        // Act
        ResultActions response = performCreateAsAdmin("Days of Wonder", "98765432100015");

        // Assert
        MvcResult result = response.andExpect(status().isCreated())
                .andExpect(jsonPath("$.name").value("Days of Wonder"))
                .andReturn();
        String publisherId = JsonPath.read(result.getResponse().getContentAsString(), "$.id");
        assertThat(result.getResponse().getHeader(HttpHeaders.LOCATION))
                .isEqualTo("http://localhost/api/publishers/" + publisherId);
        assertThat(publisherRepository.existsById(publisherId)).isTrue();
    }

    @Test
    void create_shouldReturn409_whenNameIsAlreadyUsed() throws Exception {
        // Arrange
        dataFactory.createPublisher();

        // Act
        ResultActions response = performCreateAsAdmin(PUBLISHER_NAME, "98765432100015");

        // Assert
        response.andExpect(status().isConflict());
    }

    @Test
    void create_shouldReturn409_whenSiretNumberIsAlreadyUsed() throws Exception {
        // Arrange
        dataFactory.createPublisher();

        // Act
        ResultActions response = performCreateAsAdmin("Days of Wonder", PUBLISHER_SIRET_NUMBER);

        // Assert
        response.andExpect(status().isConflict());
    }

    @Test
    void create_shouldReturn400_whenSiretNumberIsBlank() throws Exception {
        // Act
        ResultActions response = performCreateAsAdmin("Days of Wonder", "");

        // Assert
        response.andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors.siretNumber").exists());
    }

    // ---------- getById ----------

    @Test
    void getById_shouldReturn200WithoutToken_whenPublisherExists() throws Exception {
        // Arrange
        Publisher publisher = dataFactory.createPublisher();

        // Act
        ResultActions response = mockMvc.perform(get(PUBLISHER_URL, publisher.getId()));

        // Assert
        response.andExpect(status().isOk())
                .andExpect(jsonPath("$.siretNumber").value(PUBLISHER_SIRET_NUMBER));
    }

    // ---------- update ----------

    @Test
    void update_shouldReturn409_whenNewNameIsUsedByAnotherPublisher() throws Exception {
        // Arrange
        dataFactory.createPublisher();
        Publisher otherPublisher = publisherRepository.save(
                new Publisher(null, "Days of Wonder", "98765432100015", null, null));

        // Act
        ResultActions response = mockMvc.perform(put(PUBLISHER_URL, otherPublisher.getId())
                .header(HttpHeaders.AUTHORIZATION, adminToken)
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                        {"name": "%s"}
                        """.formatted(PUBLISHER_NAME)));

        // Assert
        response.andExpect(status().isConflict());
    }

    // ---------- delete ----------

    @Test
    void delete_shouldReturn204_whenPublisherHasNoEdition() throws Exception {
        // Arrange
        Publisher publisher = dataFactory.createPublisher();

        // Act
        ResultActions response = mockMvc.perform(delete(PUBLISHER_URL, publisher.getId())
                .header(HttpHeaders.AUTHORIZATION, adminToken));

        // Assert
        response.andExpect(status().isNoContent());
        assertThat(publisherRepository.existsById(publisher.getId())).isFalse();
    }

    @Test
    void delete_shouldReturn409_whenPublisherHasEditions() throws Exception {
        // Arrange
        Publisher publisher = dataFactory.createPublisher();
        dataFactory.createEdition(dataFactory.createGame(), publisher, EDITION_EAN);

        // Act
        ResultActions response = mockMvc.perform(delete(PUBLISHER_URL, publisher.getId())
                .header(HttpHeaders.AUTHORIZATION, adminToken));

        // Assert
        response.andExpect(status().isConflict());
        assertThat(publisherRepository.existsById(publisher.getId())).isTrue();
    }

    @Test
    void delete_shouldReturn403_whenUserIsClient() throws Exception {
        // Arrange
        Publisher publisher = dataFactory.createPublisher();
        String clientToken = dataFactory.bearerTokenFor(dataFactory.createClient());

        // Act
        ResultActions response = mockMvc.perform(delete(PUBLISHER_URL, publisher.getId())
                .header(HttpHeaders.AUTHORIZATION, clientToken));

        // Assert
        response.andExpect(status().isForbidden());
        assertThat(publisherRepository.existsById(publisher.getId())).isTrue();
    }
}
