package com.example.webdev2.service;

import com.example.webdev2.dto.VeterinarianWorkloadDTO;
import com.example.webdev2.model.Appointment;
import com.example.webdev2.model.Veterinarian;
import com.example.webdev2.repository.AppointmentRepository;
import com.example.webdev2.repository.VeterinarianRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

/**
 * Read-only reporting service for clinic workload summaries, restricted to
 * {@code ROLE_MANAGER} and {@code ROLE_READER}.
 */
@Service
@Transactional(readOnly = true)
public class ReportService {

    private final VeterinarianRepository veterinarianRepository;
    private final AppointmentRepository appointmentRepository;

    public ReportService(VeterinarianRepository veterinarianRepository,
                         AppointmentRepository appointmentRepository) {
        this.veterinarianRepository = veterinarianRepository;
        this.appointmentRepository = appointmentRepository;
    }

    public List<VeterinarianWorkloadDTO> getVeterinarianWorkload() {
        List<Veterinarian> vets = veterinarianRepository.findAllByOrderByIdAsc();
        Map<Long, List<Appointment>> apptsByVet = appointmentRepository.findAllWithDetails().stream()
                .collect(Collectors.groupingBy(a -> a.getVeterinarian().getId()));

        return vets.stream().map(vet -> {
            List<Appointment> vetAppts = apptsByVet.getOrDefault(vet.getId(), List.of());
            long total = vetAppts.size();
            long scheduled = vetAppts.stream()
                    .filter(a -> "SCHEDULED".equals(a.getStatus()))
                    .count();
            BigDecimal billed = vetAppts.stream()
                    .filter(a -> !"CANCELLED".equals(a.getStatus()))
                    .map(a -> a.getConsultationFee() != null ? a.getConsultationFee() : BigDecimal.ZERO)
                    .reduce(BigDecimal.ZERO, BigDecimal::add);

            return new VeterinarianWorkloadDTO(
                    vet.getId(),
                    vet.getFirstName() + " " + vet.getLastName(),
                    vet.getSpecialization(),
                    vet.getLicenseNumber(),
                    total,
                    scheduled,
                    billed
            );
        }).toList();
    }
}
