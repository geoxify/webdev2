package com.example.webdev2.service;

import com.example.webdev2.dto.VeterinarianDTO;
import com.example.webdev2.repository.VeterinarianRepository;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

/**
 * Service layer for clinic veterinarians.
 */
@Service
@Transactional(readOnly = true)
public class VeterinarianService {

    private final VeterinarianRepository veterinarianRepository;

    public VeterinarianService(VeterinarianRepository veterinarianRepository) {
        this.veterinarianRepository = veterinarianRepository;
    }

    public List<VeterinarianDTO> findAll() {
        return veterinarianRepository.findAll(Sort.by(Sort.Direction.ASC, "id")).stream()
                .map(vet -> new VeterinarianDTO(
                        vet.getId(),
                        vet.getFirstName(),
                        vet.getLastName(),
                        vet.getSpecialization(),
                        vet.getLicenseNumber()
                ))
                .toList();
    }
}
