package com.example.webdev2;

import com.example.webdev2.model.ClinicUser;
import com.example.webdev2.model.Owner;
import com.example.webdev2.model.Pet;
import com.example.webdev2.repository.ClinicUserRepository;
import com.example.webdev2.repository.OwnerRepository;
import com.example.webdev2.repository.PetRepository;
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

import java.util.UUID;

import static org.hamcrest.Matchers.*;
import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

/**
 * Full Spring Security filter-chain integration tests running against {@code vetclinic_test}
 * MySQL database with real BCrypt hashes, {@code HttpSession}, and CSRF tokens.
 */
@SpringBootTest
@DisplayName("Week 15 — F3 Authentication, CSRF, Role & Ownership Security Matrix Tests")
class Week15SecurityIntegrationTest {

    @Autowired
    private WebApplicationContext context;

    @Autowired
    private ClinicUserRepository clinicUserRepository;

    @Autowired
    private OwnerRepository ownerRepository;

    @Autowired
    private PetRepository petRepository;

    @Autowired
    private PasswordEncoder passwordEncoder;

    private MockMvc mockMvc;

    @BeforeEach
    void setupMockMvc() {
        mockMvc = MockMvcBuilders.webAppContextSetup(context)
                .apply(springSecurity())
                .build();
    }

    private record CsrfAndSession(String headerName, String token, MockHttpSession session) {
    }

    private CsrfAndSession fetchCsrf(MockHttpSession existingSession) throws Exception {
        var req = get("/api/auth/csrf");
        if (existingSession != null) {
            req.session(existingSession);
        }
        MvcResult result = mockMvc.perform(req)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.headerName").value("X-CSRF-TOKEN"))
                .andExpect(jsonPath("$.token").isNotEmpty())
                .andReturn();

        String body = result.getResponse().getContentAsString();
        String token = extractJsonField(body, "token");
        HttpSession rawSession = result.getRequest().getSession(false);
        assertNotNull(rawSession, "CSRF bootstrap must bind a session");
        return new CsrfAndSession("X-CSRF-TOKEN", token, (MockHttpSession) rawSession);
    }

    private CsrfAndSession loginAs(String username, String password) throws Exception {
        CsrfAndSession initial = fetchCsrf(null);
        MvcResult loginRes = mockMvc.perform(post("/api/auth/login")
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
                .andExpect(jsonPath("$.username").value(username))
                .andReturn();

        String loginBody = loginRes.getResponse().getContentAsString();
        assertFalse(loginBody.contains("passwordHash"), "Response must never expose passwordHash");
        assertFalse(loginBody.contains("$2"), "Response must never expose BCrypt hashes");

        MockHttpSession authedSession = (MockHttpSession) loginRes.getRequest().getSession(false);
        assertNotNull(authedSession);
        return fetchCsrf(authedSession);
    }

    @Test
    @DisplayName("Full 8-scenario security matrix + BCrypt storage + object ownership isolation")
    void testFullSecurityMatrixAndOwnershipBoundaries() throws Exception {
        String suffix = UUID.randomUUID().toString().substring(0, 8);
        String managerPass = "Mgr-" + suffix + "!9";
        String readerPass = "Rdr-" + suffix + "!9";
        String ownerPass = "Own-" + suffix + "!9";

        Owner owner1 = ownerRepository.saveAndFlush(new Owner("Alice", "Owned-" + suffix, "09171110001"));
        Owner owner2 = ownerRepository.saveAndFlush(new Owner("Bob", "Other-" + suffix, "09172220002"));
        Pet pet1 = petRepository.saveAndFlush(withOwner(new Pet("MC-OWN1-" + suffix, "Milo", "Dog", "Aspin", 3), owner1));
        Pet pet2 = petRepository.saveAndFlush(withOwner(new Pet("MC-OWN2-" + suffix, "Luna", "Cat", "Siamese", 4), owner2));

        ClinicUser manager = clinicUserRepository.saveAndFlush(new ClinicUser(
                "mgr_" + suffix, passwordEncoder.encode(managerPass), "Manager User", "ROLE_MANAGER", null, true));
        ClinicUser reader = clinicUserRepository.saveAndFlush(new ClinicUser(
                "rdr_" + suffix, passwordEncoder.encode(readerPass), "Reader User", "ROLE_READER", null, true));
        ClinicUser ownerUser = clinicUserRepository.saveAndFlush(new ClinicUser(
                "own_" + suffix, passwordEncoder.encode(ownerPass), "Alice Portal", "ROLE_OWNER", owner1.getId(), true));

        try {
            // Verify adaptive BCrypt hashing (never plaintext)
            assertTrue(manager.getPasswordHash().startsWith("$2"));
            assertNotEquals(managerPass, manager.getPasswordHash());
            assertTrue(passwordEncoder.matches(managerPass, manager.getPasswordHash()));

            // Scenario 1: Anonymous protected read denied -> 401 JSON (not HTML redirect)
            mockMvc.perform(get("/api/pets"))
                    .andExpect(status().isUnauthorized())
                    .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_JSON))
                    .andExpect(jsonPath("$.status").value(401));

            mockMvc.perform(get("/api/auth/me"))
                    .andExpect(status().isUnauthorized())
                    .andExpect(jsonPath("$.status").value(401));

            // Scenario 3: Invalid password denied -> 401 JSON
            CsrfAndSession anonCsrf = fetchCsrf(null);
            mockMvc.perform(post("/api/auth/login")
                            .session(anonCsrf.session())
                            .header(anonCsrf.headerName(), anonCsrf.token())
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("""
                                    {
                                      "username": "%s",
                                      "password": "WrongPassword!123"
                                    }
                                    """.formatted(manager.getUsername())))
                    .andExpect(status().isUnauthorized())
                    .andExpect(jsonPath("$.status").value(401));

            // Scenario 2 & 4: Valid READER login succeeds and can read protected endpoints & reports
            CsrfAndSession readerCtx = loginAs(reader.getUsername(), readerPass);
            mockMvc.perform(get("/api/pets").session(readerCtx.session()))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.content").isArray());
            mockMvc.perform(get("/api/reports/workload").session(readerCtx.session()))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$").isArray());

            // Scenario 5: Read-only role WITH VALID CSRF cannot mutate -> 403 & DB rows unchanged
            long petCountBeforeReaderDeny = petRepository.count();
            mockMvc.perform(post("/api/pets")
                            .session(readerCtx.session())
                            .header(readerCtx.headerName(), readerCtx.token())
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("""
                                    {
                                      "microchipNumber": "MC-DENY-%s",
                                      "name": "BlockedPet",
                                      "species": "Cat"
                                    }
                                    """.formatted(suffix)))
                    .andExpect(status().isForbidden())
                    .andExpect(jsonPath("$.status").value(403));
            assertEquals(petCountBeforeReaderDeny, petRepository.count(), "Denied READER write must leave pet rows unchanged");

            mockMvc.perform(delete("/api/pets/" + pet1.getId())
                            .session(readerCtx.session())
                            .header(readerCtx.headerName(), readerCtx.token()))
                    .andExpect(status().isForbidden())
                    .andExpect(jsonPath("$.status").value(403));
            assertTrue(petRepository.existsById(pet1.getId()), "Denied READER delete must not delete pet");

            // Scenario 7: Valid MANAGER session WITHOUT CSRF token is denied -> 403 & DB rows unchanged
            CsrfAndSession mgrCtx = loginAs(manager.getUsername(), managerPass);
            long petCountBeforeCsrfDeny = petRepository.count();
            mockMvc.perform(post("/api/pets")
                            .session(mgrCtx.session())
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("""
                                    {
                                      "microchipNumber": "MC-NOCSRF-%s",
                                      "name": "NoCsrfPet",
                                      "species": "Dog"
                                    }
                                    """.formatted(suffix)))
                    .andExpect(status().isForbidden())
                    .andExpect(jsonPath("$.status").value(403))
                    .andExpect(jsonPath("$.message", containsString("CSRF")));

            mockMvc.perform(post("/api/pets")
                            .session(mgrCtx.session())
                            .header("X-CSRF-TOKEN", "forged-invalid-token")
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("""
                                    {
                                      "microchipNumber": "MC-BADCSRF-%s",
                                      "name": "BadCsrfPet",
                                      "species": "Dog"
                                    }
                                    """.formatted(suffix)))
                    .andExpect(status().isForbidden())
                    .andExpect(jsonPath("$.status").value(403));
            assertEquals(petCountBeforeCsrfDeny, petRepository.count(), "Missing/invalid CSRF must leave DB unchanged");

            // Scenario 6: Authorized MANAGER WITH valid CSRF can create & delete
            MvcResult createdRes = mockMvc.perform(post("/api/pets")
                            .session(mgrCtx.session())
                            .header(mgrCtx.headerName(), mgrCtx.token())
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("""
                                    {
                                      "microchipNumber": "MC-MGR-%s",
                                      "name": "CreatedByMgr",
                                      "species": "Dog",
                                      "age": 2,
                                      "ownerId": %d
                                    }
                                    """.formatted(suffix, owner1.getId())))
                    .andExpect(status().isCreated())
                    .andExpect(jsonPath("$.name").value("CreatedByMgr"))
                    .andReturn();
            long createdPetId = Long.parseLong(extractJsonField(createdRes.getResponse().getContentAsString(), "id"));

            mockMvc.perform(delete("/api/pets/" + createdPetId)
                            .session(mgrCtx.session())
                            .header(mgrCtx.headerName(), mgrCtx.token()))
                    .andExpect(status().isNoContent());
            assertFalse(petRepository.existsById(createdPetId));

            // Scenario 8: Logout invalidates session and protected requests return 401 again
            mockMvc.perform(post("/api/auth/logout")
                            .session(mgrCtx.session())
                            .header(mgrCtx.headerName(), mgrCtx.token()))
                    .andExpect(status().isOk());

            mockMvc.perform(get("/api/pets").session(mgrCtx.session()))
                    .andExpect(status().isUnauthorized())
                    .andExpect(jsonPath("$.status").value(401));

            // Scenario 9: Object ownership isolation for ROLE_OWNER (Alice -> owner1 / pet1)
            CsrfAndSession ownerCtx = loginAs(ownerUser.getUsername(), ownerPass);

            // Scoped reads succeed for owned records only
            mockMvc.perform(get("/api/owners/" + owner1.getId()).session(ownerCtx.session()))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.id").value(owner1.getId()));
            mockMvc.perform(get("/api/pets").session(ownerCtx.session()))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.content[*].id", hasItem(pet1.getId().intValue())))
                    .andExpect(jsonPath("$.content[*].id", not(hasItem(pet2.getId().intValue()))));

            // Cross-owner read & write attempts are denied -> 403
            mockMvc.perform(get("/api/owners/" + owner2.getId()).session(ownerCtx.session()))
                    .andExpect(status().isForbidden());
            mockMvc.perform(get("/api/pets/" + pet2.getId()).session(ownerCtx.session()))
                    .andExpect(status().isForbidden());
            mockMvc.perform(get("/api/reports/workload").session(ownerCtx.session()))
                    .andExpect(status().isForbidden());

            // Direct JSON tampering trying to reassign pet1 to owner2 is denied -> 403 and owner stays owner1
            mockMvc.perform(patch("/api/pets/" + pet1.getId())
                            .session(ownerCtx.session())
                            .header(ownerCtx.headerName(), ownerCtx.token())
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("""
                                    {
                                      "age": 9,
                                      "ownerId": %d
                                    }
                                    """.formatted(owner2.getId())))
                    .andExpect(status().isForbidden());
            assertEquals(owner1.getId(), petRepository.findById(pet1.getId()).orElseThrow().getOwner().getId());

            // Valid self-update PATCH on own pet succeeds
            mockMvc.perform(patch("/api/pets/" + pet1.getId())
                            .session(ownerCtx.session())
                            .header(ownerCtx.headerName(), ownerCtx.token())
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("""
                                    {
                                      "age": 5
                                    }
                                    """))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.age").value(5));
        } finally {
            clinicUserRepository.deleteById(manager.getId());
            clinicUserRepository.deleteById(reader.getId());
            clinicUserRepository.deleteById(ownerUser.getId());
            petRepository.deleteById(pet1.getId());
            petRepository.deleteById(pet2.getId());
            ownerRepository.deleteById(owner1.getId());
            ownerRepository.deleteById(owner2.getId());
        }
    }

    private static Pet withOwner(Pet pet, Owner owner) {
        pet.setOwner(owner);
        return pet;
    }

    private static String extractJsonField(String json, String field) {
        String pattern = "\"" + field + "\"\\s*:\\s*\"?([^\",}]+)\"?";
        var matcher = java.util.regex.Pattern.compile(pattern).matcher(json);
        assertTrue(matcher.find(), "Expected field '" + field + "' in JSON: " + json);
        return matcher.group(1);
    }
}
