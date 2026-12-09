package com.example.webdev2;

import com.example.webdev2.model.ClinicUser;
import com.example.webdev2.model.Owner;
import com.example.webdev2.model.Pet;
import com.example.webdev2.model.VaccinationRecord;
import com.example.webdev2.repository.ClinicUserRepository;
import com.example.webdev2.repository.OwnerRepository;
import com.example.webdev2.repository.PetRepository;
import com.example.webdev2.repository.VaccinationRecordRepository;
import jakarta.servlet.http.HttpSession;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.WebApplicationContext;

import java.time.LocalDate;
import java.util.UUID;

import static org.hamcrest.Matchers.*;
import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

/**
 * API and Spring Security filter-chain integration tests covering anonymous denial,
 * insufficient-role denial with valid CSRF, authorized CRUD (including pet delete with
 * vaccination cascade), validation edge cases, and 404/409 resource conflict handling.
 */
@SpringBootTest
@DisplayName("Week 16 — F4 API & Security Filter-Chain Automated Tests")
class Week16ApiSecurityTest {

    @Autowired
    private WebApplicationContext context;

    @Autowired
    private ClinicUserRepository clinicUserRepository;

    @Autowired
    private OwnerRepository ownerRepository;

    @Autowired
    private PetRepository petRepository;

    @Autowired
    private VaccinationRecordRepository vaccinationRecordRepository;

    @Autowired
    private PasswordEncoder passwordEncoder;

    private MockMvc mockMvc;

    @BeforeEach
    void setupMockMvc() {
        mockMvc = MockMvcBuilders.webAppContextSetup(context)
                .apply(springSecurity())
                .build();
    }

    private record SessionCsrf(String headerName, String token, MockHttpSession session) {
    }

    private SessionCsrf fetchCsrf(MockHttpSession existing) throws Exception {
        var req = get("/api/auth/csrf");
        if (existing != null) {
            req.session(existing);
        }
        MvcResult result = mockMvc.perform(req)
                .andExpect(status().isOk())
                .andReturn();
        String token = extractJsonField(result.getResponse().getContentAsString(), "token");
        HttpSession session = result.getRequest().getSession(false);
        assertNotNull(session);
        return new SessionCsrf("X-CSRF-TOKEN", token, (MockHttpSession) session);
    }

    private SessionCsrf loginAs(String username, String password) throws Exception {
        SessionCsrf initial = fetchCsrf(null);
        MvcResult res = mockMvc.perform(post("/api/auth/login")
                        .session(initial.session())
                        .header(initial.headerName(), initial.token())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "username": "%s",
                                  "password": "%s"
                                }
                                """.formatted(username, password)))
                .andExpect(status().isOk())
                .andReturn();
        MockHttpSession authed = (MockHttpSession) res.getRequest().getSession(false);
        assertNotNull(authed);
        return fetchCsrf(authed);
    }

    @Test
    @DisplayName("API-SEC-1: Anonymous requests to protected API & report endpoints return 401 JSON")
    void anonymousRequestReturns401Json() throws Exception {
        mockMvc.perform(get("/api/pets"))
                .andExpect(status().isUnauthorized())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_JSON))
                .andExpect(jsonPath("$.status").value(401));

        mockMvc.perform(get("/api/reports/workload"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.status").value(401));
    }

    @Test
    @DisplayName("API-SEC-2: Insufficient roles with valid CSRF receive 403 and leave DB unchanged")
    void insufficientRoleWithValidCsrfReturns403() throws Exception {
        String suffix = UUID.randomUUID().toString().substring(0, 8);
        String pass = "W16-" + suffix + "!9";
        Owner owner = ownerRepository.saveAndFlush(new Owner("Scope", "Owner-" + suffix, "09173330001"));
        ClinicUser reader = clinicUserRepository.saveAndFlush(new ClinicUser(
                "w16_rdr_" + suffix, passwordEncoder.encode(pass), "Reader", "ROLE_READER", null, true));
        ClinicUser ownerUser = clinicUserRepository.saveAndFlush(new ClinicUser(
                "w16_own_" + suffix, passwordEncoder.encode(pass), "Owner", "ROLE_OWNER", owner.getId(), true));

        try {
            SessionCsrf readerCtx = loginAs(reader.getUsername(), pass);
            long beforeCount = petRepository.count();

            mockMvc.perform(post("/api/pets")
                            .session(readerCtx.session())
                            .header(readerCtx.headerName(), readerCtx.token())
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("""
                                    {
                                      "microchipNumber": "MC-RDR-%s",
                                      "name": "Denied",
                                      "species": "Cat"
                                    }
                                    """.formatted(suffix)))
                    .andExpect(status().isForbidden())
                    .andExpect(jsonPath("$.status").value(403));
            assertEquals(beforeCount, petRepository.count());

            SessionCsrf ownerCtx = loginAs(ownerUser.getUsername(), pass);
            mockMvc.perform(get("/api/reports/workload")
                            .session(ownerCtx.session()))
                    .andExpect(status().isForbidden())
                    .andExpect(jsonPath("$.status").value(403));
        } finally {
            clinicUserRepository.deleteById(reader.getId());
            clinicUserRepository.deleteById(ownerUser.getId());
            ownerRepository.deleteById(owner.getId());
        }
    }

    @Test
    @DisplayName("API-SEC-3: Authorized MANAGER with valid CSRF creates, updates (PUT), and deletes pet with vaccinations")
    void authorizedManagerCrudAndCascadeDeleteSucceeds() throws Exception {
        String suffix = UUID.randomUUID().toString().substring(0, 8);
        String pass = "W16Mgr-" + suffix + "!9";
        ClinicUser manager = clinicUserRepository.saveAndFlush(new ClinicUser(
                "w16_mgr_" + suffix, passwordEncoder.encode(pass), "Manager", "ROLE_MANAGER", null, true));
        Owner owner = ownerRepository.saveAndFlush(new Owner("Valid", "Owner-" + suffix, "09174440001"));
        Long petId = null;

        try {
            SessionCsrf mgrCtx = loginAs(manager.getUsername(), pass);

            MvcResult createRes = mockMvc.perform(post("/api/pets")
                            .session(mgrCtx.session())
                            .header(mgrCtx.headerName(), mgrCtx.token())
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("""
                                    {
                                      "microchipNumber": "MC-W16-%s",
                                      "name": "Koda",
                                      "species": "Dog",
                                      "breed": "Aspin",
                                      "age": 2,
                                      "ownerId": %d
                                    }
                                    """.formatted(suffix, owner.getId())))
                    .andExpect(status().isCreated())
                    .andExpect(jsonPath("$.name").value("Koda"))
                    .andReturn();
            petId = Long.parseLong(extractJsonField(createRes.getResponse().getContentAsString(), "id"));

            // Attach a vaccination record directly and verify PUT + DELETE work cleanly
            Pet entity = petRepository.findById(petId).orElseThrow();
            VaccinationRecord vr = new VaccinationRecord("Anti-Rabies", LocalDate.of(2026, 11, 1));
            vr.setPet(entity);
            vaccinationRecordRepository.saveAndFlush(vr);

            mockMvc.perform(put("/api/pets/" + petId)
                            .session(mgrCtx.session())
                            .header(mgrCtx.headerName(), mgrCtx.token())
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("""
                                    {
                                      "microchipNumber": "MC-W16-%s",
                                      "name": "Koda Updated",
                                      "species": "Dog",
                                      "breed": "Aspin Mix",
                                      "age": 3,
                                      "ownerId": %d
                                    }
                                    """.formatted(suffix, owner.getId())))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.name").value("Koda Updated"))
                    .andExpect(jsonPath("$.age").value(3));

            // Deleting a pet with vaccination records and zero appointments succeeds (204)
            mockMvc.perform(delete("/api/pets/" + petId)
                            .session(mgrCtx.session())
                            .header(mgrCtx.headerName(), mgrCtx.token()))
                    .andExpect(status().isNoContent());
            assertFalse(petRepository.existsById(petId));
            petId = null;
        } finally {
            if (petId != null && petRepository.existsById(petId)) {
                petRepository.deleteById(petId);
            }
            clinicUserRepository.deleteById(manager.getId());
            ownerRepository.deleteById(owner.getId());
        }
    }

    @Test
    @DisplayName("API-SEC-4: Validation rejects whitespace-padded microchip and missing PUT fields with 400 fieldErrors")
    void validationRejectsWhitespacePaddedMicrochipAndIncompletePut() throws Exception {
        String suffix = UUID.randomUUID().toString().substring(0, 8);
        String pass = "W16Val-" + suffix + "!9";
        ClinicUser manager = clinicUserRepository.saveAndFlush(new ClinicUser(
                "w16_val_" + suffix, passwordEncoder.encode(pass), "Manager", "ROLE_MANAGER", null, true));
        Pet pet = petRepository.saveAndFlush(new Pet("MC-VAL-" + suffix, "Kiwi", "Parrot", "Budgie", 1));

        try {
            SessionCsrf mgrCtx = loginAs(manager.getUsername(), pass);

            // Whitespace-padded "  A  " previously bypassed @Size(min=3) and hit MySQL CHECK -> 409!
            // Now rejected cleanly at API DTO validation -> 400 with fieldError on microchipNumber.
            mockMvc.perform(post("/api/pets")
                            .session(mgrCtx.session())
                            .header(mgrCtx.headerName(), mgrCtx.token())
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("""
                                    {
                                      "microchipNumber": "  A  ",
                                      "name": "Mochi",
                                      "species": "Cat"
                                    }
                                    """))
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.status").value(400))
                    .andExpect(jsonPath("$.errors[*].field", hasItem("microchipNumber")));

            // Incomplete PUT /api/pets/{id} missing species now returns structured 400 fieldErrors
            mockMvc.perform(put("/api/pets/" + pet.getId())
                            .session(mgrCtx.session())
                            .header(mgrCtx.headerName(), mgrCtx.token())
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("""
                                    {
                                      "microchipNumber": "MC-VAL-%s",
                                      "name": "Kiwi"
                                    }
                                    """.formatted(suffix)))
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.status").value(400))
                    .andExpect(jsonPath("$.errors[*].field", hasItem("species")));

            // Missing required ?name query parameter returns structured 400 rather than 500
            mockMvc.perform(get("/api/pets/species")
                            .session(mgrCtx.session()))
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.status").value(400))
                    .andExpect(jsonPath("$.message", containsString("name")));

            // Batch registration validates List<@Valid CreatePetRequest> elements and returns 400
            mockMvc.perform(post("/api/pets/batch")
                            .session(mgrCtx.session())
                            .header(mgrCtx.headerName(), mgrCtx.token())
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("""
                                    [
                                      {
                                        "microchipNumber": "  A  ",
                                        "name": "BadBatch",
                                        "species": "Dog"
                                      }
                                    ]
                                    """))
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.status").value(400))
                    .andExpect(jsonPath("$.errors[*].field", hasItem("microchipNumber")));
        } finally {
            petRepository.deleteById(pet.getId());
            clinicUserRepository.deleteById(manager.getId());
        }
    }

    @Test
    @DisplayName("API-SEC-5: Missing IDs return 404 and unique/FK conflicts return 409")
    void missingAndConflictingResourcesReturn404And409() throws Exception {
        String suffix = UUID.randomUUID().toString().substring(0, 8);
        String pass = "W16Cnf-" + suffix + "!9";
        ClinicUser manager = clinicUserRepository.saveAndFlush(new ClinicUser(
                "w16_cnf_" + suffix, passwordEncoder.encode(pass), "Manager", "ROLE_MANAGER", null, true));
        Owner owner = ownerRepository.saveAndFlush(new Owner("Lock", "Owner-" + suffix, "09176660001"));
        Pet existingPet = new Pet("MC-DUP-" + suffix, "Biscuit", "Dog", "Pug", 4);
        existingPet.setOwner(owner);
        existingPet = petRepository.saveAndFlush(existingPet);

        try {
            SessionCsrf mgrCtx = loginAs(manager.getUsername(), pass);

            // 404 Not Found
            mockMvc.perform(get("/api/pets/999999")
                            .session(mgrCtx.session()))
                    .andExpect(status().isNotFound())
                    .andExpect(jsonPath("$.status").value(404));

            // 409 Conflict on duplicate microchip
            mockMvc.perform(post("/api/pets")
                            .session(mgrCtx.session())
                            .header(mgrCtx.headerName(), mgrCtx.token())
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("""
                                    {
                                      "microchipNumber": "MC-DUP-%s",
                                      "name": "Duplicate",
                                      "species": "Dog"
                                    }
                                    """.formatted(suffix)))
                    .andExpect(status().isConflict())
                    .andExpect(jsonPath("$.status").value(409));

            // 409 Conflict on deleting owner with registered pet
            mockMvc.perform(delete("/api/owners/" + owner.getId())
                            .session(mgrCtx.session())
                            .header(mgrCtx.headerName(), mgrCtx.token()))
                    .andExpect(status().isConflict())
                    .andExpect(jsonPath("$.status").value(409));
        } finally {
            petRepository.deleteById(existingPet.getId());
            ownerRepository.deleteById(owner.getId());
            clinicUserRepository.deleteById(manager.getId());
        }
    }

    private static String extractJsonField(String json, String field) {
        var matcher = java.util.regex.Pattern.compile("\"" + field + "\"\\s*:\\s*\"?([^\",}]+)\"?").matcher(json);
        assertTrue(matcher.find(), "Expected field '" + field + "' in JSON: " + json);
        return matcher.group(1);
    }
}
