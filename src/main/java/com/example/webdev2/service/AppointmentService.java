package com.example.webdev2.service;

import com.example.webdev2.dto.AppointmentDTO;
import com.example.webdev2.dto.BookAppointmentRequest;
import com.example.webdev2.dto.CompleteVisitRequest;
import com.example.webdev2.exception.ResourceConflictException;
import com.example.webdev2.exception.ResourceNotFoundException;
import com.example.webdev2.model.Appointment;
import com.example.webdev2.model.Owner;
import com.example.webdev2.model.Pet;
import com.example.webdev2.model.VaccinationRecord;
import com.example.webdev2.model.Veterinarian;
import com.example.webdev2.repository.AppointmentRepository;
import com.example.webdev2.repository.PetRepository;
import com.example.webdev2.repository.VaccinationRecordRepository;
import com.example.webdev2.repository.VeterinarianRepository;
import com.example.webdev2.security.ClinicAccessGuard;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

/**
 * Service layer for veterinary clinic appointments and atomic clinic workflows.
 * All multi-record mutations run inside {@link Transactional} boundaries with explicit
 * row locking or conditional updates so partial writes roll back cleanly on failure.
 */
@Service
@Transactional(readOnly = true)
public class AppointmentService {

    public static final int MAX_DAILY_SCHEDULED_PER_VET = 5;
    public static final BigDecimal URGENT_TRIAGE_SURCHARGE = new BigDecimal("250.00");
    public static final BigDecimal VACCINE_ADMIN_SURCHARGE = new BigDecimal("350.00");

    private final AppointmentRepository appointmentRepository;
    private final PetRepository petRepository;
    private final VeterinarianRepository veterinarianRepository;
    private final VaccinationRecordRepository vaccinationRecordRepository;
    private final ClinicAccessGuard clinicAccessGuard;

    public AppointmentService(AppointmentRepository appointmentRepository,
                              PetRepository petRepository,
                              VeterinarianRepository veterinarianRepository,
                              VaccinationRecordRepository vaccinationRecordRepository,
                              ClinicAccessGuard clinicAccessGuard) {
        this.appointmentRepository = appointmentRepository;
        this.petRepository = petRepository;
        this.veterinarianRepository = veterinarianRepository;
        this.vaccinationRecordRepository = vaccinationRecordRepository;
        this.clinicAccessGuard = clinicAccessGuard;
    }

    public List<AppointmentDTO> findAll() {
        return appointmentRepository.findAllWithDetails().stream()
                .map(this::toDTO)
                .toList();
    }

    public List<AppointmentDTO> findAllScoped(Authentication auth) {
        if (auth != null && clinicAccessGuard.isOwnerRole(auth) && !clinicAccessGuard.isManagerOrReader(auth)) {
            Long ownerId = clinicAccessGuard.getAuthenticatedOwnerId(auth);
            if (ownerId == null) {
                return List.of();
            }
            return appointmentRepository.findByOwnerIdWithDetails(ownerId).stream()
                    .map(this::toDTO)
                    .toList();
        }
        return findAll();
    }

    public AppointmentDTO findById(Long id) {
        Appointment appointment = appointmentRepository.findByIdWithDetails(id)
                .orElseThrow(() -> new ResourceNotFoundException("Appointment", id));
        return toDTO(appointment);
    }

    public List<AppointmentDTO> findByPetId(Long petId) {
        if (!petRepository.existsById(petId)) {
            throw new ResourceNotFoundException("Pet", petId);
        }
        return appointmentRepository.findByPetIdWithDetails(petId).stream()
                .map(this::toDTO)
                .toList();
    }

    /**
     * Schedules a new clinic appointment using a pessimistic row lock on the selected
     * {@link Veterinarian} to prevent concurrent double-booking and over-capacity scheduling.
     * Consultation fees and initial status are computed exclusively by the server.
     */
    @Transactional
    public AppointmentDTO bookAppointment(BookAppointmentRequest request) {
        if (request == null) {
            throw new IllegalArgumentException("Request body is required.");
        }

        Veterinarian vet = veterinarianRepository.findByIdForUpdate(request.veterinarianId())
                .orElseThrow(() -> new ResourceNotFoundException("Veterinarian", request.veterinarianId()));

        Pet pet = petRepository.findById(request.petId())
                .orElseThrow(() -> new ResourceNotFoundException("Pet", request.petId()));

        if (appointmentRepository.existsByVeterinarianIdAndAppointmentDateAndStatus(
                vet.getId(), request.appointmentDate(), "SCHEDULED")) {
            throw new ResourceConflictException(
                    formatVeterinarianName(vet)
                    + " already has a scheduled appointment at that exact date and time.");
        }

        LocalDateTime dayStart = request.appointmentDate().toLocalDate().atStartOfDay();
        LocalDateTime dayEnd = dayStart.plusDays(1);
        long dailyCount = appointmentRepository.countScheduledForVetInWindow(vet.getId(), dayStart, dayEnd);
        if (dailyCount >= MAX_DAILY_SCHEDULED_PER_VET) {
            throw new ResourceConflictException(
                    formatVeterinarianName(vet)
                    + " has reached the daily capacity of " + MAX_DAILY_SCHEDULED_PER_VET
                    + " scheduled appointments on " + dayStart.toLocalDate() + ".");
        }

        BigDecimal fee = resolveBaseFeeForSpecialization(vet.getSpecialization());
        if (request.urgent()) {
            fee = fee.add(URGENT_TRIAGE_SURCHARGE);
        }

        Appointment appointment = new Appointment(
                pet,
                vet,
                request.appointmentDate(),
                request.reasonForVisit().trim(),
                "SCHEDULED"
        );
        appointment.setConsultationFee(fee);

        Appointment saved = appointmentRepository.saveAndFlush(appointment);
        return appointmentRepository.findByIdWithDetails(saved.getId())
                .map(this::toDTO)
                .orElseGet(() -> toDTO(saved));
    }

    /**
     * Atomic multi-record business workflow: transitions a {@code SCHEDULED} appointment to
     * {@code COMPLETED} with a server-computed vaccination surcharge (+350.00) AND inserts a
     * matching {@link VaccinationRecord} for the pet inside one transaction boundary.
     * Any post-write constraint failure (such as a duplicate vaccine on the same date) rolls
     * back the appointment status and fee update automatically.
     */
    @Transactional
    public AppointmentDTO completeVisitWithVaccination(Long appointmentId, CompleteVisitRequest request) {
        if (request == null) {
            throw new IllegalArgumentException("Request body is required.");
        }
        String vaccineName = request.vaccineName() != null ? request.vaccineName().trim() : "";
        if (vaccineName.isEmpty()) {
            throw new IllegalArgumentException("vaccineName is required.");
        }

        Appointment locked = appointmentRepository.findByIdForUpdate(appointmentId)
                .orElseThrow(() -> new ResourceNotFoundException("Appointment", appointmentId));

        if (!"SCHEDULED".equals(locked.getStatus())) {
            throw new ResourceConflictException(
                    "Appointment #" + appointmentId + " cannot be completed because its status is '"
                    + locked.getStatus() + "'. Only SCHEDULED appointments can be completed.");
        }

        Long petId = locked.getPet().getId();

        // Write 1: Conditional update verifying status = 'SCHEDULED' and adding server-owned surcharge.
        int changedRows = appointmentRepository.markCompletedWithSurcharge(appointmentId, VACCINE_ADMIN_SURCHARGE);
        if (changedRows != 1) {
            throw new ResourceConflictException(
                    "Appointment #" + appointmentId + " was modified concurrently and is no longer SCHEDULED.");
        }

        // Write 2: Persist the administered vaccination record (flushed immediately inside the transaction).
        Pet managedPet = petRepository.findById(petId)
                .orElseThrow(() -> new ResourceNotFoundException("Pet", petId));
        VaccinationRecord record = new VaccinationRecord(vaccineName, request.vaccinationDate());
        record.setPet(managedPet);
        vaccinationRecordRepository.saveAndFlush(record);

        Appointment updated = appointmentRepository.findByIdWithDetails(appointmentId)
                .orElseThrow(() -> new ResourceNotFoundException("Appointment", appointmentId));
        return toDTO(updated);
    }

    /**
     * Cancels a {@code SCHEDULED} appointment atomically under a pessimistic lock.
     */
    @Transactional
    public AppointmentDTO cancelAppointment(Long appointmentId) {
        Appointment locked = appointmentRepository.findByIdForUpdate(appointmentId)
                .orElseThrow(() -> new ResourceNotFoundException("Appointment", appointmentId));

        if (!"SCHEDULED".equals(locked.getStatus())) {
            throw new ResourceConflictException(
                    "Appointment #" + appointmentId + " cannot be cancelled because its status is '"
                    + locked.getStatus() + "'.");
        }

        locked.setStatus("CANCELLED");
        Appointment saved = appointmentRepository.saveAndFlush(locked);
        return toDTO(saved);
    }

    private BigDecimal resolveBaseFeeForSpecialization(String specialization) {
        if (specialization == null) {
            return new BigDecimal("550.00");
        }
        String lower = specialization.toLowerCase();
        if (lower.contains("avian") || lower.contains("exotic")) {
            return new BigDecimal("700.00");
        }
        if (lower.contains("internal")) {
            return new BigDecimal("650.00");
        }
        if (lower.contains("surgery") || lower.contains("general")) {
            return new BigDecimal("500.00");
        }
        return new BigDecimal("550.00");
    }

    private String formatVeterinarianName(Veterinarian vet) {
        String first = vet.getFirstName() != null ? vet.getFirstName().trim() : "";
        String last = vet.getLastName() != null ? vet.getLastName().trim() : "";
        String full = (first + " " + last).trim();
        if (full.regionMatches(true, 0, "Dr.", 0, 3)) {
            return full;
        }
        return "Dr. " + full;
    }

    private AppointmentDTO toDTO(Appointment appointment) {
        Pet pet = appointment.getPet();
        Owner owner = pet.getOwner();
        Veterinarian vet = appointment.getVeterinarian();

        Long ownerId = owner != null ? owner.getId() : null;
        String ownerName = owner != null ? owner.getFirstName() + " " + owner.getLastName() : null;

        return new AppointmentDTO(
                appointment.getId(),
                appointment.getAppointmentDate(),
                appointment.getReasonForVisit(),
                appointment.getStatus(),
                appointment.getConsultationFee(),
                pet.getId(),
                pet.getName(),
                pet.getSpecies(),
                ownerId,
                ownerName,
                vet.getId(),
                vet.getFirstName() + " " + vet.getLastName(),
                vet.getSpecialization()
        );
    }
}
