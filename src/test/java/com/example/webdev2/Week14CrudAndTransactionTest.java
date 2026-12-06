package com.example.webdev2;

import com.example.webdev2.model.Appointment;
import com.example.webdev2.model.Owner;
import com.example.webdev2.model.Pet;
import com.example.webdev2.model.VaccinationRecord;
import com.example.webdev2.model.Veterinarian;
import com.example.webdev2.repository.AppointmentRepository;
import com.example.webdev2.repository.OwnerRepository;
import com.example.webdev2.repository.PetRepository;
import com.example.webdev2.repository.VaccinationRecordRepository;
import com.example.webdev2.repository.VeterinarianRepository;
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
import org.springframework.web.context.WebApplicationContext;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

import static org.hamcrest.Matchers.*;
import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

/**
 * Integration tests executed against real committed MySQL transactions (no test-level rollback)
 * so {@code @Transactional} commit and post-write rollback boundaries are verified authentically.
 */
@SpringBootTest
@WithMockUser(username = "clinic_manager", roles = {"MANAGER"})
@DisplayName("Week 14 — F2 Two-Resource CRUD & Atomic Transaction Rollback Tests")
class Week14CrudAndTransactionTest {

    @Autowired
    private WebApplicationContext context;

    @Autowired
    private OwnerRepository ownerRepository;

    @Autowired
    private PetRepository petRepository;

    @Autowired
    private VeterinarianRepository veterinarianRepository;

    @Autowired
    private AppointmentRepository appointmentRepository;

    @Autowired
    private VaccinationRecordRepository vaccinationRecordRepository;

    private MockMvc mockMvc;

    @BeforeEach
    void setupMockMvc() {
        mockMvc = MockMvcBuilders.webAppContextSetup(context).build();
    }

    @Test
    @DisplayName("Owner full CRUD (POST/GET/PUT/PATCH/DELETE), validation 400, and 409 conflict when pets exist")
    void testOwnerCrudAndConflictPolicy() throws Exception {
        // 1. Invalid phone (< 7 chars) -> 400 with fieldErrors
        mockMvc.perform(post("/api/owners")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "firstName": "",
                                  "lastName": "Reyes",
                                  "phoneNumber": "123"
                                }
                                """))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400))
                .andExpect(jsonPath("$.errors", hasSize(greaterThanOrEqualTo(2))));

        // 2. Create Owner -> 201 Created + Location
        MvcResult createOwnerRes = mockMvc.perform(post("/api/owners")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "firstName": "Lucia",
                                  "lastName": "Reyes",
                                  "phoneNumber": "09175550199"
                                }
                                """))
                .andExpect(status().isCreated())
                .andExpect(header().string("Location", containsString("/api/owners/")))
                .andExpect(jsonPath("$.firstName").value("Lucia"))
                .andReturn();

        long ownerId = Long.parseLong(createOwnerRes.getResponse().getContentAsString()
                .replaceAll(".*\"id\"\\s*:\\s*(\\d+).*", "$1"));
        Long petId = null;

        try {
            // 3. PUT full replacement
            mockMvc.perform(put("/api/owners/" + ownerId)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("""
                                    {
                                      "firstName": "Lucia Marie",
                                      "lastName": "Reyes-Cruz",
                                      "phoneNumber": "09175550222"
                                    }
                                    """))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.firstName").value("Lucia Marie"))
                    .andExpect(jsonPath("$.lastName").value("Reyes-Cruz"));

            // 4. PATCH partial update (phoneNumber only)
            mockMvc.perform(patch("/api/owners/" + ownerId)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("""
                                    {
                                      "phoneNumber": "09175550333"
                                    }
                                    """))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.firstName").value("Lucia Marie"))
                    .andExpect(jsonPath("$.phoneNumber").value("09175550333"));

            // 5. Link a Pet to this Owner -> DELETE owner must return 409 Conflict
            MvcResult createPetRes = mockMvc.perform(post("/api/pets")
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("""
                                    {
                                      "microchipNumber": "MC-W14-OWN-%d",
                                      "name": "Chibi",
                                      "species": "Cat",
                                      "breed": "Calico",
                                      "age": 1,
                                      "ownerId": %d
                                    }
                                    """.formatted(ownerId, ownerId)))
                    .andExpect(status().isCreated())
                    .andReturn();
            petId = Long.parseLong(createPetRes.getResponse().getContentAsString()
                    .replaceAll(".*\"id\"\\s*:\\s*(\\d+).*", "$1"));

            mockMvc.perform(delete("/api/owners/" + ownerId))
                    .andExpect(status().isConflict())
                    .andExpect(jsonPath("$.message", containsString("still have registered pets")));

            // 6. Delete Pet first (204), then delete Owner (204) -> GET returns 404
            mockMvc.perform(delete("/api/pets/" + petId))
                    .andExpect(status().isNoContent());
            petId = null;

            mockMvc.perform(delete("/api/owners/" + ownerId))
                    .andExpect(status().isNoContent());

            mockMvc.perform(get("/api/owners/" + ownerId))
                    .andExpect(status().isNotFound());
        } finally {
            if (petId != null && petRepository.existsById(petId)) {
                petRepository.deleteById(petId);
            }
            if (ownerRepository.existsById(ownerId)) {
                ownerRepository.deleteById(ownerId);
            }
        }
    }

    @Test
    @DisplayName("Atomic visit workflow commits 2 tables on success and rolls back Write 1 on duplicate vaccine failure")
    void testAtomicCompleteVisitSuccessAndPostWriteRollback() throws Exception {
        Owner owner = ownerRepository.saveAndFlush(new Owner("Test", "Workflow", "09179990001"));
        Pet pet = new Pet("MC-W14-TX-" + System.nanoTime(), "Toby", "Dog", "Corgi", 2);
        pet.addVaccinationRecord(new VaccinationRecord("Anti-Rabies", LocalDate.of(2026, 10, 1)));
        owner.addPet(pet);
        owner = ownerRepository.saveAndFlush(owner);
        Pet savedPet = owner.getPets().get(0);

        Veterinarian vet = veterinarianRepository.saveAndFlush(
                new Veterinarian("Dr. Clara", "Bautista", "General Practice & Surgery", "PRC-W14-" + System.nanoTime()));

        Appointment appt = null;
        Appointment appt2 = null;

        try {
            // 1. Book appointment through business endpoint (server calculates fee: 500 + 250 urgent = 750)
            MvcResult bookRes = mockMvc.perform(post("/api/appointments/book")
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("""
                                    {
                                      "petId": %d,
                                      "veterinarianId": %d,
                                      "appointmentDate": "2026-12-22T10:30:00",
                                      "reasonForVisit": "Annual wellness and booster",
                                      "urgent": true
                                    }
                                    """.formatted(savedPet.getId(), vet.getId())))
                    .andExpect(status().isCreated())
                    .andExpect(jsonPath("$.status").value("SCHEDULED"))
                    .andExpect(jsonPath("$.consultationFee").value(750.00))
                    .andReturn();

            long apptId = Long.parseLong(bookRes.getResponse().getContentAsString()
                    .replaceAll(".*\"id\"\\s*:\\s*(\\d+).*", "$1"));
            appt = appointmentRepository.findById(apptId).orElseThrow();

            // 2. Deleting a pet with an existing appointment must return 409 Conflict
            mockMvc.perform(delete("/api/pets/" + savedPet.getId()))
                    .andExpect(status().isConflict())
                    .andExpect(jsonPath("$.message", containsString("appointment history")));

            // 3. Controlled Post-Write Failure: duplicate (pet_id, vaccine_name, vaccination_date)
            //    Write 1 updates appointment.status = 'COMPLETED' & fee += 350.00;
            //    Write 2 violates uk_pet_vaccine_date -> RuntimeException -> full rollback!
            mockMvc.perform(post("/api/appointments/" + apptId + "/complete-visit")
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("""
                                    {
                                      "vaccineName": "Anti-Rabies",
                                      "vaccinationDate": "2026-10-01"
                                    }
                                    """))
                    .andExpect(status().isConflict())
                    .andExpect(jsonPath("$.message", containsString("rolled back")));

            // Verify in fresh DB state that Write 1 was completely rolled back!
            Appointment afterFailure = appointmentRepository.findById(apptId).orElseThrow();
            assertEquals("SCHEDULED", afterFailure.getStatus(), "Status must remain SCHEDULED after rollback");
            assertEquals(0, new BigDecimal("750.00").compareTo(afterFailure.getConsultationFee()),
                    "Consultation fee must remain 750.00 after rollback");
            assertEquals(1, vaccinationRecordRepository.findByPetId(savedPet.getId()).size(),
                    "Vaccination count must remain 1 after rollback");

            // 4. Success path: valid new vaccine -> both tables commit atomically (750 + 350 = 1100.00)
            mockMvc.perform(post("/api/appointments/" + apptId + "/complete-visit")
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("""
                                    {
                                      "vaccineName": "5-in-1 DHPP Booster",
                                      "vaccinationDate": "2026-12-22"
                                    }
                                    """))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.status").value("COMPLETED"))
                    .andExpect(jsonPath("$.consultationFee").value(1100.00));

            Appointment afterSuccess = appointmentRepository.findById(apptId).orElseThrow();
            assertEquals("COMPLETED", afterSuccess.getStatus());
            assertEquals(0, new BigDecimal("1100.00").compareTo(afterSuccess.getConsultationFee()));
            List<VaccinationRecord> vaccines = vaccinationRecordRepository.findByPetId(savedPet.getId());
            assertEquals(2, vaccines.size());

            // 5. Completing an already COMPLETED appointment returns 409 Conflict
            mockMvc.perform(post("/api/appointments/" + apptId + "/complete-visit")
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("""
                                    {
                                      "vaccineName": "Bordetella",
                                      "vaccinationDate": "2026-12-23"
                                    }
                                    """))
                    .andExpect(status().isConflict());

            // 6. Book a second appointment & cancel it atomically
            appt2 = appointmentRepository.saveAndFlush(new Appointment(
                    savedPet, vet, LocalDateTime.of(2026, 12, 25, 14, 0),
                    "Follow-up check", "SCHEDULED"));
            mockMvc.perform(patch("/api/appointments/" + appt2.getId() + "/cancel"))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.status").value("CANCELLED"));
            mockMvc.perform(patch("/api/appointments/" + appt2.getId() + "/cancel"))
                    .andExpect(status().isConflict());
        } finally {
            if (appt != null && appointmentRepository.existsById(appt.getId())) {
                appointmentRepository.deleteById(appt.getId());
            }
            if (appt2 != null && appointmentRepository.existsById(appt2.getId())) {
                appointmentRepository.deleteById(appt2.getId());
            }
            if (petRepository.existsById(savedPet.getId())) {
                petRepository.deleteById(savedPet.getId());
            }
            if (ownerRepository.existsById(owner.getId())) {
                ownerRepository.deleteById(owner.getId());
            }
            if (veterinarianRepository.existsById(vet.getId())) {
                veterinarianRepository.deleteById(vet.getId());
            }
        }
    }
}
