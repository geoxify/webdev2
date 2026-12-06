package com.example.webdev2;

import com.example.webdev2.model.Appointment;
import com.example.webdev2.model.Owner;
import com.example.webdev2.model.Pet;
import com.example.webdev2.model.VaccinationRecord;
import com.example.webdev2.model.Veterinarian;
import com.example.webdev2.repository.AppointmentRepository;
import com.example.webdev2.repository.OwnerRepository;
import com.example.webdev2.repository.PetRepository;
import com.example.webdev2.repository.VeterinarianRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.context.WebApplicationContext;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;

import static org.hamcrest.Matchers.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.options;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@Transactional
@WithMockUser(username = "clinic_manager", roles = {"MANAGER"})
@DisplayName("Week 13 — F1 Frontend & Related Resource API Integration Tests")
class Week13FrontendApiIntegrationTest {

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

    private MockMvc mockMvc;

    @BeforeEach
    void setupMockMvc() {
        mockMvc = MockMvcBuilders.webAppContextSetup(context).build();
    }

    @Test
    @DisplayName("GET /index.html serves standalone vanilla HTML/JS clinic portal")
    void testStaticFrontendServed() throws Exception {
        mockMvc.perform(get("/index.html"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("Paws &amp; Care Clinic Directory")))
                .andExpect(content().string(containsString("app.js")));
    }

    @Test
    @DisplayName("GET /api/pets with unmatched species returns 200 empty Page content")
    void testEmptySpeciesFilterReturnsSuccessfulEmptyPage() throws Exception {
        mockMvc.perform(get("/api/pets").param("species", "Dragon"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content").isArray())
                .andExpect(jsonPath("$.content", hasSize(0)))
                .andExpect(jsonPath("$.totalElements").value(0));
    }

    @Test
    @DisplayName("GET /api/owners, /api/owners/{id}, /api/veterinarians, /api/appointments, /api/pets/{id}/vaccinations return DTOs")
    void testRelatedResourceReadEndpointsAnd404s() throws Exception {
        Owner owner = new Owner("Elena", "Vega", "09178889999");
        Pet pet = new Pet("MC-W13-001", "Pochi", "Dog", "Shih Tzu", 3);
        pet.addVaccinationRecord(new VaccinationRecord("Anti-Rabies", LocalDate.of(2026, 10, 1)));
        owner.addPet(pet);
        Owner savedOwner = ownerRepository.saveAndFlush(owner);

        Veterinarian vet = veterinarianRepository.saveAndFlush(
                new Veterinarian("Dr. Marco", "Lim", "Dentistry", "PRC-VET-W13-901"));

        Appointment appt = new Appointment(
                pet, vet, LocalDateTime.of(2026, 12, 18, 10, 0),
                "Dental check", "SCHEDULED");
        appt.setConsultationFee(new BigDecimal("600.00"));
        Appointment savedAppt = appointmentRepository.saveAndFlush(appt);

        mockMvc.perform(get("/api/owners"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[*].firstName", hasItem("Elena")));

        mockMvc.perform(get("/api/owners/" + savedOwner.getId()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.firstName").value("Elena"))
                .andExpect(jsonPath("$.pets[0].name").value("Pochi"));

        mockMvc.perform(get("/api/owners/999999"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.status").value(404));

        mockMvc.perform(get("/api/veterinarians"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[*].licenseNumber", hasItem("PRC-VET-W13-901")));

        mockMvc.perform(get("/api/appointments"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[*].petName", hasItem("Pochi")));

        mockMvc.perform(get("/api/appointments/" + savedAppt.getId()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.consultationFee").value(600.00))
                .andExpect(jsonPath("$.veterinarianName").value("Dr. Marco Lim"));

        mockMvc.perform(get("/api/appointments/999999"))
                .andExpect(status().isNotFound());

        mockMvc.perform(get("/api/appointments/pet/" + pet.getId()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].reasonForVisit").value("Dental check"));

        mockMvc.perform(get("/api/pets/" + pet.getId() + "/vaccinations"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].vaccineName").value("Anti-Rabies"));

        mockMvc.perform(get("/api/pets/999999/vaccinations"))
                .andExpect(status().isNotFound());
    }

    @Test
    @DisplayName("CORS preflight OPTIONS /api/pets allows http://localhost:5500")
    void testCorsAllowsStaticDevServerOrigin() throws Exception {
        mockMvc.perform(options("/api/pets")
                        .header("Origin", "http://localhost:5500")
                        .header("Access-Control-Request-Method", "GET"))
                .andExpect(status().isOk())
                .andExpect(header().string("Access-Control-Allow-Origin", "http://localhost:5500"))
                .andExpect(header().string("Access-Control-Allow-Credentials", "true"));
    }
}
