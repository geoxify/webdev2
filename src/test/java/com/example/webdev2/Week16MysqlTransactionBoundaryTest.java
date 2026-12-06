package com.example.webdev2;

import com.example.webdev2.dto.AppointmentDTO;
import com.example.webdev2.dto.CompleteVisitRequest;
import com.example.webdev2.model.Appointment;
import com.example.webdev2.model.Owner;
import com.example.webdev2.model.Pet;
import com.example.webdev2.model.VaccinationRecord;
import com.example.webdev2.model.Veterinarian;
import com.example.webdev2.repository.AppointmentRepository;
import com.example.webdev2.repository.OwnerRepository;
import com.example.webdev2.repository.PetRepository;
import com.example.webdev2.repository.VeterinarianRepository;
import com.example.webdev2.service.AppointmentService;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.TransactionDefinition;
import org.springframework.transaction.support.TransactionTemplate;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.Map;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Real MySQL transaction boundary integration tests.
 * <p>
 * Intentionally NOT annotated with {@code @Transactional} on the test class or methods
 * so {@link AppointmentService#completeVisitWithVaccination} commits or rolls back its own
 * production {@code @Transactional} proxy boundary, and post-conditions are verified in an
 * independent {@code PROPAGATION_REQUIRES_NEW} transaction via {@link JdbcTemplate}.
 */
@SpringBootTest
@DisplayName("Week 16 — F4 Real MySQL Transaction Commit & Post-Write Rollback Tests")
class Week16MysqlTransactionBoundaryTest {

    @Autowired
    private AppointmentService appointmentService;

    @Autowired
    private OwnerRepository ownerRepository;

    @Autowired
    private PetRepository petRepository;

    @Autowired
    private VeterinarianRepository veterinarianRepository;

    @Autowired
    private AppointmentRepository appointmentRepository;

    @Autowired
    private JdbcTemplate jdbcTemplate;

    @Autowired
    private PlatformTransactionManager transactionManager;

    private TransactionTemplate requiresNewReadTemplate() {
        TransactionTemplate template = new TransactionTemplate(transactionManager);
        template.setPropagationBehavior(TransactionDefinition.PROPAGATION_REQUIRES_NEW);
        template.setReadOnly(true);
        return template;
    }

    @Test
    @DisplayName("MYSQL-TX-1: Valid completeVisitWithVaccination commits both appointment and vaccination_record")
    void commitsAppointmentUpdateAndVaccinationRecordAtomically() {
        String suffix = UUID.randomUUID().toString().substring(0, 8);
        Owner owner = ownerRepository.saveAndFlush(new Owner("TxCommit", "Owner-" + suffix, "09177770001"));
        Pet pet = new Pet("MC-TXC-" + suffix, "Choco", "Dog", "Aspin", 3);
        owner.addPet(pet);
        owner = ownerRepository.saveAndFlush(owner);
        Pet savedPet = owner.getPets().get(0);

        Veterinarian vet = veterinarianRepository.saveAndFlush(
                new Veterinarian("Dr. Commit", "Vet-" + suffix, "General Practice", "PRC-TXC-" + suffix));

        Appointment appt = new Appointment(savedPet, vet, LocalDateTime.of(2026, 12, 28, 9, 0), "Booster visit", "SCHEDULED");
        appt.setConsultationFee(new BigDecimal("500.00"));
        appt = appointmentRepository.saveAndFlush(appt);
        Long apptId = appt.getId();
        Long petId = savedPet.getId();

        try {
            // Execute across real Spring @Transactional service boundary
            AppointmentDTO result = appointmentService.completeVisitWithVaccination(
                    apptId,
                    new CompleteVisitRequest("5-in-1 DHPP", LocalDate.of(2026, 12, 28))
            );
            assertEquals("COMPLETED", result.status());
            assertEquals(0, new BigDecimal("850.00").compareTo(result.consultationFee()));

            // Verify independently from a brand-new REQUIRES_NEW database transaction (no L1 cache)
            TransactionTemplate readTx = requiresNewReadTemplate();
            Map<String, Object> apptRow = readTx.execute(status ->
                    jdbcTemplate.queryForMap(
                            "SELECT status, consultation_fee FROM appointment WHERE id = ?",
                            apptId
                    )
            );
            Integer vaccineCount = readTx.execute(status ->
                    jdbcTemplate.queryForObject(
                            "SELECT COUNT(*) FROM vaccination_record WHERE pet_id = ? AND vaccine_name = ? AND vaccination_date = ?",
                            Integer.class,
                            petId, "5-in-1 DHPP", LocalDate.of(2026, 12, 28)
                    )
            );

            assertNotNull(apptRow);
            assertEquals("COMPLETED", apptRow.get("status"));
            assertEquals(0, new BigDecimal("850.00").compareTo((BigDecimal) apptRow.get("consultation_fee")));
            assertEquals(1, vaccineCount);
        } finally {
            appointmentRepository.deleteById(apptId);
            petRepository.deleteById(petId);
            ownerRepository.deleteById(owner.getId());
            veterinarianRepository.deleteById(vet.getId());
        }
    }

    @Test
    @DisplayName("MYSQL-TX-2: Post-write uk_pet_vaccine_date failure rolls back Write 1 across real service boundary")
    void rollsBackAppointmentUpdateAfterPostWriteVaccineConstraintFailure() {
        String suffix = UUID.randomUUID().toString().substring(0, 8);
        Owner owner = ownerRepository.saveAndFlush(new Owner("TxRollback", "Owner-" + suffix, "09178880001"));
        Pet pet = new Pet("MC-TXR-" + suffix, "Kobe", "Dog", "Beagle", 4);
        pet.addVaccinationRecord(new VaccinationRecord("Anti-Rabies", LocalDate.of(2026, 10, 1)));
        owner.addPet(pet);
        owner = ownerRepository.saveAndFlush(owner);
        Pet savedPet = owner.getPets().get(0);

        Veterinarian vet = veterinarianRepository.saveAndFlush(
                new Veterinarian("Dr. Rollback", "Vet-" + suffix, "Internal Medicine", "PRC-TXR-" + suffix));

        Appointment appt = new Appointment(savedPet, vet, LocalDateTime.of(2026, 12, 29, 11, 0), "Follow-up", "SCHEDULED");
        appt.setConsultationFee(new BigDecimal("650.00"));
        appt = appointmentRepository.saveAndFlush(appt);
        Long apptId = appt.getId();
        Long petId = savedPet.getId();

        try {
            // Write 1 updates appointment (status='COMPLETED', fee += 350.00), then Write 2 hits
            // uk_pet_vaccine_date ('Anti-Rabies', '2026-10-01') -> DataIntegrityViolationException -> ROLLBACK.
            assertThrows(DataIntegrityViolationException.class, () ->
                    appointmentService.completeVisitWithVaccination(
                            apptId,
                            new CompleteVisitRequest("Anti-Rabies", LocalDate.of(2026, 10, 1))
                    )
            );

            // Independently read both tables in a fresh REQUIRES_NEW JDBC transaction
            TransactionTemplate readTx = requiresNewReadTemplate();
            Map<String, Object> apptRow = readTx.execute(status ->
                    jdbcTemplate.queryForMap(
                            "SELECT status, consultation_fee FROM appointment WHERE id = ?",
                            apptId
                    )
            );
            Integer vaccineCount = readTx.execute(status ->
                    jdbcTemplate.queryForObject(
                            "SELECT COUNT(*) FROM vaccination_record WHERE pet_id = ?",
                            Integer.class,
                            petId
                    )
            );

            assertNotNull(apptRow);
            assertEquals("SCHEDULED", apptRow.get("status"), "Write 1 status change must be rolled back in MySQL");
            assertEquals(0, new BigDecimal("650.00").compareTo((BigDecimal) apptRow.get("consultation_fee")),
                    "Write 1 fee surcharge must be rolled back in MySQL");
            assertEquals(1, vaccineCount, "No duplicate vaccination_record row may exist after rollback");
        } finally {
            appointmentRepository.deleteById(apptId);
            petRepository.deleteById(petId);
            ownerRepository.deleteById(owner.getId());
            veterinarianRepository.deleteById(vet.getId());
        }
    }
}
