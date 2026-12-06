package com.example.webdev2.service;

import com.example.webdev2.dto.OwnerDTO;
import com.example.webdev2.dto.OwnerDetailDTO;
import com.example.webdev2.dto.PetDTO;
import com.example.webdev2.exception.ResourceNotFoundException;
import com.example.webdev2.model.Owner;
import com.example.webdev2.repository.OwnerRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

/**
 * Service layer for pet owners. Maps {@link Owner} entities and their pet collections
 * to safe DTOs within a read-only transaction boundary.
 */
@Service
@Transactional(readOnly = true)
public class OwnerService {

    private final OwnerRepository ownerRepository;
    private final PetService petService;

    public OwnerService(OwnerRepository ownerRepository, PetService petService) {
        this.ownerRepository = ownerRepository;
        this.petService = petService;
    }

    public List<OwnerDTO> findAll() {
        return ownerRepository.findAllByOrderByIdAsc().stream()
                .map(owner -> new OwnerDTO(
                        owner.getId(),
                        owner.getFirstName(),
                        owner.getLastName(),
                        owner.getPhoneNumber(),
                        owner.getPets().size()
                ))
                .toList();
    }

    public OwnerDetailDTO findById(Long id) {
        Owner owner = ownerRepository.findWithPetsById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Owner", id));
        List<PetDTO> pets = owner.getPets().stream()
                .map(petService::toDTO)
                .toList();
        return new OwnerDetailDTO(
                owner.getId(),
                owner.getFirstName(),
                owner.getLastName(),
                owner.getPhoneNumber(),
                pets
        );
    }
}
