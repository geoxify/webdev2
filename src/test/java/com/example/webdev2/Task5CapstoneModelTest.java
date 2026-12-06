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
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

@SpringBootTest
@Transactional
@DisplayName("Task 5 — Capstone Milestone 2: Veterinary Clinic ERD Persistence Smoke Test")
class Task5CapstoneModelTest {

    private static final Logger log = LoggerFactory.getLogger(Task5CapstoneModelTest.class);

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

    @Test
    @DisplayName("Saves Owner -> Pet -> VaccinationRecord + Veterinarian -> Appointment graph and reads it back")
    void testSaveAndReadBackVetClinicObjectGraph() {
        Owner owner = new Owner("Geoff", "Cariño", "09171234567");
        Pet pet = new Pet("MC-CAP-2026-01", "Kobe", "Dog", "Shiba Inu", 3);
        pet.addVaccinationRecord(new VaccinationRecord("Anti-Rabies", LocalDate.of(2026, 9, 15)));
        pet.addVaccinationRecord(new VaccinationRecord("5-in-1 DHPP", LocalDate.of(2026, 10, 1)));
        owner.addPet(pet);

        Owner savedOwner = ownerRepository.saveAndFlush(owner);

        Veterinarian vet = veterinarianRepository.saveAndFlush(
                new Veterinarian("Dr. Elena", "Mendoza", "Small Animal Medicine", "PRC-VET-8841"));

        Appointment appointment = new Appointment(
                pet,
                vet,
                LocalDateTime.of(2026, 12, 10, 10, 30),
                "Annual wellness check and booster",
                "SCHEDULED"
        );
        pet.getAppointments().add(appointment);
        vet.getAppointments().add(appointment);
        Appointment savedAppt = appointmentRepository.saveAndFlush(appointment);

        Owner loadedOwner = ownerRepository.findWithPetsById(savedOwner.getId()).orElseThrow();
        List<VaccinationRecord> vaccines = vaccinationRecordRepository.findByPetId(pet.getId());
        List<Appointment> detailedAppointments = appointmentRepository.findAllWithDetails();

        assertEquals(1, loadedOwner.getPets().size());
        assertEquals("Kobe", loadedOwner.getPets().get(0).getName());
        assertEquals(2, vaccines.size());
        assertTrue(detailedAppointments.stream().anyMatch(a ->
                a.getId().equals(savedAppt.getId())
                        && "Kobe".equals(a.getPet().getName())
                        && "Geoff".equals(a.getPet().getOwner().getFirstName())
                        && "Dr. Elena".equals(a.getVeterinarian().getFirstName())));

        log.info("Task 5 Smoke Test — Owner={}, Pets={}, Vaccinations={}, Appointments={}",
                loadedOwner, loadedOwner.getPets(), vaccines, detailedAppointments);
    }
}
