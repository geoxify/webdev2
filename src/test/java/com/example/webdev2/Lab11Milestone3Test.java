package com.example.webdev2;

import com.example.webdev2.controller.PetController;
import com.example.webdev2.exception.GlobalExceptionHandler;
import com.example.webdev2.service.PetService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.context.WebApplicationContext;

import static org.hamcrest.Matchers.*;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@Transactional
@WithMockUser(username = "clinic_manager", roles = {"MANAGER"})
@DisplayName("Lab 11 — Capstone Milestone 3 Hardening Tests")
class Lab11Milestone3Test {

    @Autowired
    private WebApplicationContext context;

    private MockMvc mockMvc;

    @BeforeEach
    void setupMockMvc() {
        mockMvc = MockMvcBuilders.webAppContextSetup(context).build();
    }

    @Test
    @DisplayName("Task 1 & 2: POST /api/pets with invalid fields returns 400 ErrorResponse with field errors")
    void testValidationErrorsReturnStructuredErrorResponse() throws Exception {
        String invalidJson = """
                {
                  "microchipNumber": "",
                  "name": " ",
                  "species": "",
                  "age": -3
                }
                """;

        mockMvc.perform(post("/api/pets")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(invalidJson))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400))
                .andExpect(jsonPath("$.message", containsString("Validation failed")))
                .andExpect(jsonPath("$.timestamp").isNotEmpty())
                .andExpect(jsonPath("$.errors").isArray())
                .andExpect(jsonPath("$.errors[*].field", hasItems("microchipNumber", "name", "species", "age")));
    }

    @Test
    @DisplayName("Task 1: @Size constraint rejects too-short microchipNumber with field error")
    void testSizeConstraintValidation() throws Exception {
        String shortChipJson = """
                {
                  "microchipNumber": "AB",
                  "name": "Mochi",
                  "species": "Cat",
                  "age": 2
                }
                """;

        mockMvc.perform(post("/api/pets")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(shortChipJson))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400))
                .andExpect(jsonPath("$.errors[?(@.field == 'microchipNumber')].message",
                        hasItem(containsString("between 3 and 50"))));
    }

    @Test
    @DisplayName("Task 2: GET non-existent pet returns 404 ErrorResponse with consistent shape")
    void testNotFoundReturnsErrorResponse() throws Exception {
        mockMvc.perform(get("/api/pets/999999"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.status").value(404))
                .andExpect(jsonPath("$.message").value("Pet with ID 999999 was not found."))
                .andExpect(jsonPath("$.timestamp").isNotEmpty())
                .andExpect(jsonPath("$.errors").value(nullValue()));
    }

    @Test
    @DisplayName("Task 2: Unhandled Exception returns 500 ErrorResponse with safe message")
    void testGenericExceptionReturnsSafe500ErrorResponse() throws Exception {
        PetService failingService = mock(PetService.class);
        when(failingService.findById(42L)).thenThrow(new RuntimeException("Sensitive DB connection string leak"));

        MockMvc standalone = MockMvcBuilders
                .standaloneSetup(new PetController(failingService))
                .setControllerAdvice(new GlobalExceptionHandler())
                .build();

        standalone.perform(get("/api/pets/42"))
                .andExpect(status().isInternalServerError())
                .andExpect(jsonPath("$.status").value(500))
                .andExpect(jsonPath("$.message").value("An unexpected internal server error occurred."))
                .andExpect(jsonPath("$.message", not(containsString("Sensitive DB"))))
                .andExpect(jsonPath("$.timestamp").isNotEmpty())
                .andExpect(jsonPath("$.errors").value(nullValue()));
    }

    @Test
    @DisplayName("Task 3: CORS preflight OPTIONS /api/pets allows http://localhost:3000 and credentials")
    void testCorsPreflightHeaders() throws Exception {
        mockMvc.perform(options("/api/pets")
                        .header("Origin", "http://localhost:3000")
                        .header("Access-Control-Request-Method", "POST"))
                .andExpect(status().isOk())
                .andExpect(header().string("Access-Control-Allow-Origin", "http://localhost:3000"))
                .andExpect(header().string("Access-Control-Allow-Credentials", "true"))
                .andExpect(header().string("Access-Control-Allow-Methods", containsString("POST")));
    }

    @Test
    @DisplayName("Task 4: Pagination, sorting, species filtering, and max size cap work on GET /api/pets")
    void testPaginationFilteringAndSizeCap() throws Exception {
        // 1. Paginated and sorted (supports both sort=name,asc and sort=name&direction=asc)
        mockMvc.perform(get("/api/pets")
                        .param("page", "0")
                        .param("size", "5")
                        .param("sort", "name,asc"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content").isArray())
                .andExpect(jsonPath("$.content", hasSize(lessThanOrEqualTo(5))))
                .andExpect(jsonPath("$.size").value(5))
                .andExpect(jsonPath("$.totalElements", greaterThanOrEqualTo(6)))
                .andExpect(jsonPath("$.totalPages", greaterThanOrEqualTo(2)));

        // 2. Filtered by species
        mockMvc.perform(get("/api/pets")
                        .param("species", "Dog"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content").isArray())
                .andExpect(jsonPath("$.content", hasSize(greaterThanOrEqualTo(3))))
                .andExpect(jsonPath("$.content[*].species", everyItem(equalToIgnoringCase("Dog"))));

        // 3. Max page size cap (?size=999 capped to 100)
        mockMvc.perform(get("/api/pets")
                        .param("size", "999"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.size").value(100));
    }
}
