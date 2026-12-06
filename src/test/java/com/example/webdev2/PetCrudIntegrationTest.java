package com.example.webdev2;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.context.WebApplicationContext;

import static org.hamcrest.Matchers.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@Transactional
@WithMockUser(username = "clinic_manager", roles = {"MANAGER"})
@DisplayName("Pet CRUD Integration Tests")
class PetCrudIntegrationTest {

    @Autowired
    private WebApplicationContext context;

    private MockMvc mockMvc;

    @BeforeEach
    void setupMockMvc() {
        mockMvc = MockMvcBuilders.webAppContextSetup(context).build();
    }

    @Test
    @DisplayName("POST, GET, PUT, DELETE /api/pets return expected status codes and payloads")
    void testFullCrudLifecycle() throws Exception {
        String createJson = """
                {
                  "microchipNumber": "MC-CRUD-101",
                  "name": "Choco",
                  "species": "Dog",
                  "breed": "Poodle"
                }
                """;

        MvcResult postResult = mockMvc.perform(post("/api/pets")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(createJson))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.id").isNumber())
                .andExpect(jsonPath("$.microchipNumber").value("MC-CRUD-101"))
                .andExpect(jsonPath("$.name").value("Choco"))
                .andReturn();

        String responseBody = postResult.getResponse().getContentAsString();
        long createdId = Long.parseLong(responseBody.replaceAll(".*\"id\"\\s*:\\s*(\\d+).*", "$1"));

        mockMvc.perform(get("/api/pets"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content", hasSize(greaterThanOrEqualTo(1))))
                .andExpect(jsonPath("$.totalElements", greaterThanOrEqualTo(1)));

        mockMvc.perform(get("/api/pets/" + createdId))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.name").value("Choco"));

        String updateJson = """
                {
                  "microchipNumber": "MC-CRUD-101",
                  "name": "Choco Jr.",
                  "species": "Dog",
                  "breed": "Toy Poodle"
                }
                """;

        mockMvc.perform(put("/api/pets/" + createdId)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(updateJson))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.name").value("Choco Jr."))
                .andExpect(jsonPath("$.breed").value("Toy Poodle"));

        mockMvc.perform(delete("/api/pets/" + createdId))
                .andExpect(status().isNoContent());

        mockMvc.perform(get("/api/pets/" + createdId))
                .andExpect(status().isNotFound());
    }

    @Test
    @DisplayName("Derived and JPQL query endpoints filter by species, name, and distinct species")
    void testQueryEndpoints() throws Exception {
        mockMvc.perform(get("/api/pets/species").param("name", "dog"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(greaterThanOrEqualTo(3))))
                .andExpect(jsonPath("$[*].species", everyItem(equalToIgnoringCase("Dog"))));

        mockMvc.perform(get("/api/pets/search").param("keyword", "lu"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[*].name", hasItem("Luna")));

        mockMvc.perform(get("/api/pets/species-list"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasItems("Dog", "Cat", "Parrot")));
    }
}
