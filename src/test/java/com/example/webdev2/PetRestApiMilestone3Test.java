package com.example.webdev2;

import com.example.webdev2.controller.PetController;
import com.example.webdev2.exception.GlobalExceptionHandler;
import com.example.webdev2.service.PetService;
import jakarta.persistence.Entity;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.http.MediaType;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.context.WebApplicationContext;

import java.lang.reflect.Method;
import java.lang.reflect.Parameter;
import java.lang.reflect.ParameterizedType;
import java.lang.reflect.Type;
import java.util.List;
import java.util.Map;

import static org.hamcrest.Matchers.*;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@Transactional
@WithMockUser(username = "clinic_manager", roles = {"MANAGER"})
@DisplayName("Lab 10 — Capstone Milestone 3 RESTful CRUD API Tests")
class PetRestApiMilestone3Test {

    @Autowired
    private WebApplicationContext context;

    private MockMvc mockMvc;

    @BeforeEach
    void setupMockMvc() {
        mockMvc = MockMvcBuilders.webAppContextSetup(context).build();
    }

    @Test
    @DisplayName("Task 2: GET /api/pets returns 200 empty Page when no pets exist")
    void testGetAllReturnsEmptyArrayWhenNoRecords() throws Exception {
        PetService emptyService = mock(PetService.class);
        when(emptyService.findAll(0, 20, "id", "asc", null))
                .thenReturn(new PageImpl<>(List.of(), PageRequest.of(0, 20), 0));
        MockMvc standalone = MockMvcBuilders
                .standaloneSetup(new PetController(emptyService))
                .setControllerAdvice(new GlobalExceptionHandler())
                .build();

        standalone.perform(get("/api/pets"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content", hasSize(0)))
                .andExpect(jsonPath("$.totalElements").value(0));
    }

    @Test
    @DisplayName("Task 2: Response DTO excludes entity-internal fields and GET unknown ID returns 404")
    void testGetByIdExcludesEntityInternalsAndHandlesNotFound() throws Exception {
        mockMvc.perform(get("/api/pets/1"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(1))
                .andExpect(jsonPath("$.microchipNumber").isNotEmpty())
                .andExpect(jsonPath("$.vaccinationRecords").doesNotExist())
                .andExpect(jsonPath("$.appointments").doesNotExist())
                .andExpect(jsonPath("$.owner").doesNotExist());

        mockMvc.perform(get("/api/pets/999999"))
                .andExpect(status().isNotFound());
    }

    @Test
    @DisplayName("Task 3: POST /api/pets returns 201 Created with Location header and 400 on invalid input")
    void testCreateWithLocationAndValidation() throws Exception {
        String validJson = """
                {
                  "microchipNumber": "MC-LOC-2026-01",
                  "name": "Mochi",
                  "species": "Cat",
                  "breed": "Scottish Fold",
                  "age": 2
                }
                """;

        MvcResult result = mockMvc.perform(post("/api/pets")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(validJson))
                .andExpect(status().isCreated())
                .andExpect(header().exists("Location"))
                .andExpect(jsonPath("$.id").isNumber())
                .andExpect(jsonPath("$.microchipNumber").value("MC-LOC-2026-01"))
                .andExpect(jsonPath("$.name").value("Mochi"))
                .andExpect(jsonPath("$.age").value(2))
                .andReturn();

        String body = result.getResponse().getContentAsString();
        String id = body.replaceAll(".*\"id\"\\s*:\\s*(\\d+).*", "$1");
        String location = result.getResponse().getHeader("Location");
        assertNotNull(location);
        assertTrue(location.endsWith("/api/pets/" + id), "Expected Location to end with /api/pets/" + id + ", got: " + location);

        String invalidJson = """
                {
                  "microchipNumber": "",
                  "name": "NoChip",
                  "species": "Dog"
                }
                """;

        mockMvc.perform(post("/api/pets")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(invalidJson))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message", containsString("microchipNumber")));
    }

    @Test
    @DisplayName("Task 4: PUT replaces fully, PATCH updates only non-null fields, DELETE returns 204 then 404")
    void testPutPatchDeleteAndIdempotency() throws Exception {
        String createJson = """
                {
                  "microchipNumber": "MC-T4-2026-01",
                  "name": "Kobe",
                  "species": "Dog",
                  "breed": "Shiba Inu",
                  "age": 3
                }
                """;

        MvcResult created = mockMvc.perform(post("/api/pets")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(createJson))
                .andExpect(status().isCreated())
                .andReturn();

        String id = created.getResponse().getContentAsString().replaceAll(".*\"id\"\\s*:\\s*(\\d+).*", "$1");

        // PUT full replacement (omitting age clears it to null; all fields overwritten)
        String putJson = """
                {
                  "microchipNumber": "MC-T4-2026-01",
                  "name": "Kobe Updated",
                  "species": "Dog",
                  "breed": "Akita"
                }
                """;

        mockMvc.perform(put("/api/pets/" + id)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(putJson))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.name").value("Kobe Updated"))
                .andExpect(jsonPath("$.breed").value("Akita"))
                .andExpect(jsonPath("$.age").value(nullValue()));

        // PATCH partial update (only age changes; name, species, breed, microchipNumber remain intact)
        String patchJson = """
                {
                  "age": 4
                }
                """;

        mockMvc.perform(patch("/api/pets/" + id)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(patchJson))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.microchipNumber").value("MC-T4-2026-01"))
                .andExpect(jsonPath("$.name").value("Kobe Updated"))
                .andExpect(jsonPath("$.species").value("Dog"))
                .andExpect(jsonPath("$.breed").value("Akita"))
                .andExpect(jsonPath("$.age").value(4));

        // 404 for unknown IDs on PUT, PATCH, DELETE
        mockMvc.perform(put("/api/pets/999999").contentType(MediaType.APPLICATION_JSON).content(putJson))
                .andExpect(status().isNotFound());
        mockMvc.perform(patch("/api/pets/999999").contentType(MediaType.APPLICATION_JSON).content(patchJson))
                .andExpect(status().isNotFound());
        mockMvc.perform(delete("/api/pets/999999"))
                .andExpect(status().isNotFound());

        // DELETE returns 204, second DELETE returns 404
        mockMvc.perform(delete("/api/pets/" + id))
                .andExpect(status().isNoContent());

        mockMvc.perform(delete("/api/pets/" + id))
                .andExpect(status().isNotFound());
    }

    @Test
    @DisplayName("Task 5: Duplicate microchipNumber triggers 409 Conflict")
    void testConflictOnDuplicateMicrochip() throws Exception {
        String duplicateJson = """
                {
                  "microchipNumber": "MC-2026-001",
                  "name": "Duplicate Bantay",
                  "species": "Dog",
                  "breed": "Aspin"
                }
                """;

        mockMvc.perform(post("/api/pets")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(duplicateJson))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.message", containsString("MC-2026-001")));
    }

    @Test
    @DisplayName("Task 5 Smoke Check: POST -> GET -> PUT -> PATCH -> DELETE -> GET(404)")
    void testMilestone3FullSmokeCheck() throws Exception {
        // 1. POST -> 201
        String createJson = """
                {
                  "microchipNumber": "MC-SMOKE-2026",
                  "name": "Nori",
                  "species": "Cat",
                  "breed": "Ragdoll",
                  "age": 1
                }
                """;
        MvcResult postResult = mockMvc.perform(post("/api/pets")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(createJson))
                .andExpect(status().isCreated())
                .andExpect(header().exists("Location"))
                .andReturn();
        String newId = postResult.getResponse().getContentAsString().replaceAll(".*\"id\"\\s*:\\s*(\\d+).*", "$1");

        // 2. GET /{new-id} -> 200
        mockMvc.perform(get("/api/pets/" + newId))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.name").value("Nori"));

        // 3. PUT /{id} -> 200
        String putJson = """
                {
                  "microchipNumber": "MC-SMOKE-2026",
                  "name": "Nori Deluxe",
                  "species": "Cat",
                  "breed": "British Shorthair",
                  "age": 2
                }
                """;
        mockMvc.perform(put("/api/pets/" + newId)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(putJson))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.name").value("Nori Deluxe"))
                .andExpect(jsonPath("$.breed").value("British Shorthair"));

        // 4. PATCH /{id} -> 200 (only age changes; other fields unchanged)
        mockMvc.perform(patch("/api/pets/" + newId)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"age\": 5}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.name").value("Nori Deluxe"))
                .andExpect(jsonPath("$.breed").value("British Shorthair"))
                .andExpect(jsonPath("$.age").value(5));

        // 5. DELETE /{id} -> 204
        mockMvc.perform(delete("/api/pets/" + newId))
                .andExpect(status().isNoContent());

        // 6. GET /{deleted-id} -> 404
        mockMvc.perform(get("/api/pets/" + newId))
                .andExpect(status().isNotFound());
    }

    @Test
    @DisplayName("Task 5 DTO Audit: No @RestController method exposes any @Entity in return or @RequestBody types")
    void testDtoLayerAuditNoEntitiesInRestControllers() {
        Map<String, Object> restControllers = context.getBeansWithAnnotation(RestController.class);
        assertFalse(restControllers.isEmpty());

        for (Object bean : restControllers.values()) {
            Class<?> controllerClass = bean.getClass();
            // Handle CGLIB proxies if present
            if (controllerClass.getName().contains("$$")) {
                controllerClass = controllerClass.getSuperclass();
            }
            for (Method method : controllerClass.getDeclaredMethods()) {
                assertNoEntityInType(method.getGenericReturnType(),
                        controllerClass.getSimpleName() + "." + method.getName() + " return type");
                for (Parameter param : method.getParameters()) {
                    if (param.isAnnotationPresent(RequestBody.class)) {
                        assertNoEntityInType(param.getParameterizedType(),
                                controllerClass.getSimpleName() + "." + method.getName() + " @RequestBody " + param.getName());
                    }
                }
            }
        }
    }

    private void assertNoEntityInType(Type type, String location) {
        if (type instanceof Class<?> clazz) {
            assertFalse(clazz.isAnnotationPresent(Entity.class),
                    "JPA @Entity " + clazz.getSimpleName() + " must not appear in " + location);
        } else if (type instanceof ParameterizedType pt) {
            for (Type arg : pt.getActualTypeArguments()) {
                assertNoEntityInType(arg, location);
            }
        }
    }
}
