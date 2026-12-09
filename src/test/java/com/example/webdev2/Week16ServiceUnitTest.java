package com.example.webdev2;

import com.example.webdev2.dto.AppointmentDTO;
import com.example.webdev2.dto.BookAppointmentRequest;
import com.example.webdev2.dto.CreatePetRequest;
import com.example.webdev2.dto.VeterinarianWorkloadDTO;
import com.example.webdev2.exception.DuplicateMicrochipException;
import com.example.webdev2.exception.ResourceConflictException;
import com.example.webdev2.model.Appointment;
import com.example.webdev2.model.Owner;
import com.example.webdev2.model.Pet;
import com.example.webdev2.model.Veterinarian;
import com.example.webdev2.repository.AppointmentRepository;
import com.example.webdev2.repository.OwnerRepository;
import com.example.webdev2.repository.PetRepository;
import com.example.webdev2.repository.VaccinationRecordRepository;
import com.example.webdev2.repository.VeterinarianRepository;
import com.example.webdev2.security.ClinicAccessGuard;
import com.example.webdev2.service.AppointmentService;
import com.example.webdev2.service.PetService;
import com.example.webdev2.service.ReportService;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;

/**
 * Pure Mockito unit tests isolating business rules in {@link AppointmentService},
 * {@link PetService}, and {@link ReportService} without booting Spring or MySQL.
 */
@ExtendWith(MockitoExtension.class)
@DisplayName("Week 16 — F4 Isolated Service Business-Rule Unit Tests")
class Week16ServiceUnitTest {

    @Mock
    private AppointmentRepository appointmentRepository;

    @Mock
    private PetRepository petRepository;

    @Mock
    private OwnerRepository ownerRepository;

    @Mock
    private VeterinarianRepository veterinarianRepository;

    @Mock
    private VaccinationRecordRepository vaccinationRecordRepository;

    @Mock
    private ClinicAccessGuard clinicAccessGuard;

    @InjectMocks
    private AppointmentService appointmentService;

    @InjectMocks
    private PetService petService;

    @InjectMocks
    private ReportService reportService;

    @Test
    @DisplayName("Rejects booking when veterinarian already has a SCHEDULED appointment at that exact slot")
    void rejectsDuplicateAppointmentSlotForSameVet() {
        LocalDateTime slot = LocalDateTime.of(2026, 12, 24, 10, 0);
        Veterinarian vet = new Veterinarian("Dr. Elena", "Torres", "Canine & Feline Internal Medicine", "PRC-2022");
        vet.setId(2L);
        Pet pet = new Pet("MC-UNIT-01", "Mochi", "Cat", "Siamese", 2);
        pet.setId(10L);

        when(veterinarianRepository.findByIdForUpdate(2L)).thenReturn(Optional.of(vet));
        when(petRepository.findById(10L)).thenReturn(Optional.of(pet));
        when(appointmentRepository.existsByVeterinarianIdAndAppointmentDateAndStatus(2L, slot, "SCHEDULED"))
                .thenReturn(true);

        BookAppointmentRequest request = new BookAppointmentRequest(10L, 2L, slot, "Dental check", false);

        ResourceConflictException ex = assertThrows(ResourceConflictException.class,
                () -> appointmentService.bookAppointment(request));
        assertTrue(ex.getMessage().contains("already has a scheduled appointment"));
        assertFalse(ex.getMessage().contains("Dr. Dr."));
        assertTrue(ex.getMessage().startsWith("Dr. Elena Torres "));
        verify(appointmentRepository, never()).saveAndFlush(any());
    }

    @Test
    @DisplayName("Rejects booking when veterinarian reaches daily capacity of 5 scheduled visits")
    void rejectsBookingWhenVetDailyCapacityReached() {
        LocalDateTime slot = LocalDateTime.of(2026, 12, 24, 15, 30);
        Veterinarian vet = new Veterinarian("Dr. Roberto", "Cruz", "General Practice & Surgery", "PRC-2021");
        vet.setId(1L);
        Pet pet = new Pet("MC-UNIT-02", "Bantay", "Dog", "Aspin", 4);
        pet.setId(1L);

        when(veterinarianRepository.findByIdForUpdate(1L)).thenReturn(Optional.of(vet));
        when(petRepository.findById(1L)).thenReturn(Optional.of(pet));
        when(appointmentRepository.existsByVeterinarianIdAndAppointmentDateAndStatus(1L, slot, "SCHEDULED"))
                .thenReturn(false);
        when(appointmentRepository.countScheduledForVetInWindow(eq(1L), any(LocalDateTime.class), any(LocalDateTime.class)))
                .thenReturn((long) AppointmentService.MAX_DAILY_SCHEDULED_PER_VET);

        BookAppointmentRequest request = new BookAppointmentRequest(1L, 1L, slot, "Annual checkup", false);

        ResourceConflictException ex = assertThrows(ResourceConflictException.class,
                () -> appointmentService.bookAppointment(request));
        assertTrue(ex.getMessage().contains("daily capacity"));
        assertFalse(ex.getMessage().contains("Dr. Dr."));
        assertTrue(ex.getMessage().startsWith("Dr. Roberto Cruz "));
        verify(appointmentRepository, never()).saveAndFlush(any());
    }

    @Test
    @DisplayName("Computes server-side fee for specialization plus urgent triage surcharge")
    void computesServerConsultationFeeWithUrgentSurcharge() {
        LocalDateTime slot = LocalDateTime.of(2026, 12, 26, 9, 0);
        Veterinarian vet = new Veterinarian("Dr. Samuel", "Navarro", "Avian & Exotic Animals", "PRC-2023");
        vet.setId(3L);
        Owner owner = new Owner("Ana", "Reyes", "09451122334");
        owner.setId(4L);
        Pet pet = new Pet("MC-UNIT-03", "Coco", "Parrot", "African Grey", 1);
        pet.setId(4L);
        pet.setOwner(owner);

        when(veterinarianRepository.findByIdForUpdate(3L)).thenReturn(Optional.of(vet));
        when(petRepository.findById(4L)).thenReturn(Optional.of(pet));
        when(appointmentRepository.existsByVeterinarianIdAndAppointmentDateAndStatus(3L, slot, "SCHEDULED"))
                .thenReturn(false);
        when(appointmentRepository.countScheduledForVetInWindow(eq(3L), any(LocalDateTime.class), any(LocalDateTime.class)))
                .thenReturn(1L);
        when(appointmentRepository.saveAndFlush(any(Appointment.class))).thenAnswer(inv -> {
            Appointment saved = inv.getArgument(0);
            saved.setId(99L);
            return saved;
        });
        when(appointmentRepository.findByIdWithDetails(99L)).thenReturn(Optional.empty());

        BookAppointmentRequest request = new BookAppointmentRequest(4L, 3L, slot, "  Wing check  ", true);
        AppointmentDTO result = appointmentService.bookAppointment(request);

        assertEquals(99L, result.id());
        assertEquals("SCHEDULED", result.status());
        assertEquals("Wing check", result.reasonForVisit());
        assertEquals(0, new BigDecimal("950.00").compareTo(result.consultationFee()),
                "Avian/Exotic base 700.00 + urgent 250.00 must equal 950.00");
    }

    @Test
    @DisplayName("Rejects pet creation when trimmed microchip already exists case-insensitively")
    void rejectsDuplicateMicrochipOnPetCreate() {
        CreatePetRequest request = new CreatePetRequest("  mc-2026-001  ", "Bantay Clone", "Dog", "Aspin", 2, null);
        when(petRepository.existsByMicrochipNumberIgnoreCase("mc-2026-001")).thenReturn(true);

        assertThrows(DuplicateMicrochipException.class, () -> petService.create(request));
        verify(petRepository, never()).save(any());
    }

    @Test
    @DisplayName("Blocks pet deletion when appointment history exists")
    void rejectsDeletePetWhenAppointmentHistoryExists() {
        Pet pet = new Pet("MC-2026-001", "Bantay", "Dog", "Aspin", 4);
        pet.setId(1L);
        when(petRepository.findById(1L)).thenReturn(Optional.of(pet));
        when(appointmentRepository.existsByPetId(1L)).thenReturn(true);

        ResourceConflictException ex = assertThrows(ResourceConflictException.class,
                () -> petService.deleteById(1L));
        assertTrue(ex.getMessage().contains("appointment history"));
        verify(petRepository, never()).delete(any());
    }

    @Test
    @DisplayName("Delegates veterinarian workload report to single aggregate repository query")
    void delegatesWorkloadReportToAggregateQuery() {
        List<VeterinarianWorkloadDTO> expected = List.of(
                new VeterinarianWorkloadDTO(1L, "Dr. Roberto Cruz", "General Practice", "PRC-01", 2L, 0L, new BigDecimal("950.00"))
        );
        when(veterinarianRepository.findVeterinarianWorkload()).thenReturn(expected);

        List<VeterinarianWorkloadDTO> actual = reportService.getVeterinarianWorkload();
        assertEquals(expected, actual);
        verify(veterinarianRepository, times(1)).findVeterinarianWorkload();
    }
}
