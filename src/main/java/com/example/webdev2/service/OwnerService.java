package com.example.webdev2.service;

import com.example.webdev2.dto.OwnerDTO;
import com.example.webdev2.dto.OwnerDetailDTO;
import com.example.webdev2.dto.OwnerUpsertRequest;
import com.example.webdev2.dto.PatchOwnerRequest;
import com.example.webdev2.dto.PetDTO;
import com.example.webdev2.exception.ResourceConflictException;
import com.example.webdev2.exception.ResourceNotFoundException;
import com.example.webdev2.model.Owner;
import com.example.webdev2.repository.OwnerRepository;
import com.example.webdev2.repository.PetRepository;
import com.example.webdev2.security.ClinicAccessGuard;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

/**
 * Service layer for pet owners. Maps {@link Owner} entities and their pet collections
 * to safe DTOs and enforces owner CRUD validation and referential deletion rules.
 */
@Service
@Transactional(readOnly = true)
public class OwnerService {

    private final OwnerRepository ownerRepository;
    private final PetRepository petRepository;
    private final PetService petService;
    private final ClinicAccessGuard clinicAccessGuard;

    public OwnerService(OwnerRepository ownerRepository,
                        PetRepository petRepository,
                        PetService petService,
                        ClinicAccessGuard clinicAccessGuard) {
        this.ownerRepository = ownerRepository;
        this.petRepository = petRepository;
        this.petService = petService;
        this.clinicAccessGuard = clinicAccessGuard;
    }

    public List<OwnerDTO> findAll() {
        return ownerRepository.findAllByOrderByIdAsc().stream()
                .map(this::toDTO)
                .toList();
    }

    public List<OwnerDTO> findAllScoped(Authentication auth) {
        if (auth != null && clinicAccessGuard.isOwnerRole(auth) && !clinicAccessGuard.isManagerOrReader(auth)) {
            Long ownerId = clinicAccessGuard.getAuthenticatedOwnerId(auth);
            if (ownerId == null) {
                return List.of();
            }
            return ownerRepository.findByIdOrderByIdAsc(ownerId).stream()
                    .map(this::toDTO)
                    .toList();
        }
        return findAll();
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

    @Transactional
    public OwnerDTO create(OwnerUpsertRequest request) {
        if (request == null) {
            throw new IllegalArgumentException("Request body is required.");
        }
        Owner owner = new Owner(
                requireTrimmed(request.getFirstName(), "firstName", 1),
                requireTrimmed(request.getLastName(), "lastName", 1),
                requireTrimmed(request.getPhoneNumber(), "phoneNumber", 7)
        );
        return toDTO(ownerRepository.saveAndFlush(owner));
    }

    @Transactional
    public OwnerDTO update(Long id, OwnerUpsertRequest request) {
        Owner current = ownerRepository.findWithPetsById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Owner", id));
        if (request == null) {
            throw new IllegalArgumentException("Request body is required.");
        }
        current.setFirstName(requireTrimmed(request.getFirstName(), "firstName", 1));
        current.setLastName(requireTrimmed(request.getLastName(), "lastName", 1));
        current.setPhoneNumber(requireTrimmed(request.getPhoneNumber(), "phoneNumber", 7));
        return toDTO(ownerRepository.saveAndFlush(current));
    }

    @Transactional
    public OwnerDTO patch(Long id, PatchOwnerRequest request) {
        Owner current = ownerRepository.findWithPetsById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Owner", id));
        if (request == null) {
            throw new IllegalArgumentException("Request body is required.");
        }
        if (request.getFirstName() != null) {
            current.setFirstName(requireTrimmed(request.getFirstName(), "firstName", 1));
        }
        if (request.getLastName() != null) {
            current.setLastName(requireTrimmed(request.getLastName(), "lastName", 1));
        }
        if (request.getPhoneNumber() != null) {
            current.setPhoneNumber(requireTrimmed(request.getPhoneNumber(), "phoneNumber", 7));
        }
        return toDTO(ownerRepository.saveAndFlush(current));
    }

    @Transactional
    public void deleteById(Long id) {
        Owner owner = ownerRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Owner", id));
        if (petRepository.existsByOwnerId(id)) {
            throw new ResourceConflictException(
                    "Cannot delete Owner #" + id + " (" + owner.getFirstName() + " " + owner.getLastName()
                    + ") because they still have registered pets.");
        }
        ownerRepository.delete(owner);
    }

    private OwnerDTO toDTO(Owner owner) {
        return new OwnerDTO(
                owner.getId(),
                owner.getFirstName(),
                owner.getLastName(),
                owner.getPhoneNumber(),
                owner.getPets() != null ? owner.getPets().size() : 0
        );
    }

    private static String requireTrimmed(String value, String fieldName, int minLength) {
        if (value == null || value.isBlank()) {
            throw new IllegalArgumentException(fieldName + " is required.");
        }
        String trimmed = value.trim();
        if (trimmed.length() < minLength) {
            throw new IllegalArgumentException(fieldName + " must be at least " + minLength + " characters.");
        }
        return trimmed;
    }
}
