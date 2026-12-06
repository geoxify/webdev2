package com.example.webdev2.service;

import com.example.webdev2.dto.AppointmentDTO;
import com.example.webdev2.exception.ResourceNotFoundException;
import com.example.webdev2.model.Appointment;
import com.example.webdev2.model.Owner;
import com.example.webdev2.model.Pet;
import com.example.webdev2.model.Veterinarian;
import com.example.webdev2.repository.AppointmentRepository;
import com.example.webdev2.repository.PetRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

/**
 * Service layer for veterinary clinic appointments. Maps join-fetched associations
 * into {@link AppointmentDTO} inside the transaction boundary.
 */
@Service
@Transactional(readOnly = true)
public class AppointmentService {

    private final AppointmentRepository appointmentRepository;
    private final PetRepository petRepository;

    public AppointmentService(AppointmentRepository appointmentRepository, PetRepository petRepository) {
        this.appointmentRepository = appointmentRepository;
        this.petRepository = petRepository;
    }

    public List<AppointmentDTO> findAll() {
        return appointmentRepository.findAllWithDetails().stream()
                .map(this::toDTO)
                .toList();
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
