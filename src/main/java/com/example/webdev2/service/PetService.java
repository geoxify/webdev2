package com.example.webdev2.service;

import com.example.webdev2.dto.CreatePetRequest;
import com.example.webdev2.dto.PetDTO;
import com.example.webdev2.dto.UpdatePetRequest;
import com.example.webdev2.exception.DuplicateMicrochipException;
import com.example.webdev2.model.Owner;
import com.example.webdev2.model.Pet;
import com.example.webdev2.repository.OwnerRepository;
import com.example.webdev2.repository.PetRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Optional;

/**
 * Service layer for veterinary clinic pets. Handles business validation, uniqueness checks,
 * persistence, and entity-to-DTO mapping so JPA entities never cross into REST controller responses.
 */
@Service
@Transactional(readOnly = true)
public class PetService {

    private final PetRepository petRepository;
    private final OwnerRepository ownerRepository;

    public PetService(PetRepository petRepository, OwnerRepository ownerRepository) {
        this.petRepository = petRepository;
        this.ownerRepository = ownerRepository;
    }

    /**
     * Maps a {@link Pet} JPA entity to a safe {@link PetDTO} response object.
     */
    public PetDTO toDTO(Pet pet) {
        Long ownerId = pet.getOwner() != null ? pet.getOwner().getId() : null;
        return new PetDTO(
                pet.getId(),
                pet.getMicrochipNumber(),
                pet.getName(),
                pet.getSpecies(),
                pet.getBreed(),
                pet.getAge(),
                ownerId
        );
    }

    public List<PetDTO> findAll() {
        return petRepository.findAll().stream()
                .map(this::toDTO)
                .toList();
    }

    public Optional<PetDTO> findById(Long id) {
        return petRepository.findById(id).map(this::toDTO);
    }

    @Transactional
    public PetDTO create(CreatePetRequest request) {
        if (request == null) {
            throw new IllegalArgumentException("Request body is required.");
        }
        String microchip = requireNonBlank(request.getMicrochipNumber(), "microchipNumber");
        if (petRepository.existsByMicrochipNumberIgnoreCase(microchip)) {
            throw new DuplicateMicrochipException(microchip);
        }

        Pet pet = new Pet();
        pet.setMicrochipNumber(microchip);
        pet.setName(requireNonBlank(request.getName(), "name"));
        pet.setSpecies(requireNonBlank(request.getSpecies(), "species"));
        pet.setBreed(trimOrNull(request.getBreed()));
        pet.setAge(validateAge(request.getAge()));
        pet.setOwner(resolveOwner(request.getOwnerId()));

        Pet saved = petRepository.save(pet);
        return toDTO(saved);
    }

    @Transactional
    public Optional<PetDTO> update(Long id, UpdatePetRequest request) {
        Optional<Pet> existing = petRepository.findById(id);
        if (existing.isEmpty()) {
            return Optional.empty();
        }
        if (request == null) {
            throw new IllegalArgumentException("Request body is required.");
        }

        String microchip = requireNonBlank(request.getMicrochipNumber(), "microchipNumber");
        if (petRepository.existsByMicrochipNumberIgnoreCaseAndIdNot(microchip, id)) {
            throw new DuplicateMicrochipException(microchip);
        }

        Pet current = existing.get();
        current.setMicrochipNumber(microchip);
        current.setName(requireNonBlank(request.getName(), "name"));
        current.setSpecies(requireNonBlank(request.getSpecies(), "species"));
        current.setBreed(trimOrNull(request.getBreed()));
        current.setAge(validateAge(request.getAge()));
        current.setOwner(resolveOwner(request.getOwnerId()));

        return Optional.of(toDTO(petRepository.save(current)));
    }

    @Transactional
    public Optional<PetDTO> patch(Long id, UpdatePetRequest request) {
        Optional<Pet> existing = petRepository.findById(id);
        if (existing.isEmpty()) {
            return Optional.empty();
        }
        if (request == null) {
            throw new IllegalArgumentException("Request body is required.");
        }

        Pet current = existing.get();
        if (request.getMicrochipNumber() != null) {
            String microchip = requireNonBlank(request.getMicrochipNumber(), "microchipNumber");
            if (petRepository.existsByMicrochipNumberIgnoreCaseAndIdNot(microchip, id)) {
                throw new DuplicateMicrochipException(microchip);
            }
            current.setMicrochipNumber(microchip);
        }
        if (request.getName() != null) {
            current.setName(requireNonBlank(request.getName(), "name"));
        }
        if (request.getSpecies() != null) {
            current.setSpecies(requireNonBlank(request.getSpecies(), "species"));
        }
        if (request.getBreed() != null) {
            current.setBreed(trimOrNull(request.getBreed()));
        }
        if (request.getAge() != null) {
            current.setAge(validateAge(request.getAge()));
        }
        if (request.getOwnerId() != null) {
            current.setOwner(resolveOwner(request.getOwnerId()));
        }

        return Optional.of(toDTO(petRepository.save(current)));
    }

    @Transactional
    public boolean deleteById(Long id) {
        if (!petRepository.existsById(id)) {
            return false;
        }
        petRepository.deleteById(id);
        return true;
    }

    public List<PetDTO> getPetsBySpecies(String species) {
        return petRepository.findBySpeciesIgnoreCase(species).stream()
                .map(this::toDTO)
                .toList();
    }

    public List<PetDTO> searchPetsByName(String keyword) {
        return petRepository.findByNameContainingIgnoreCase(keyword).stream()
                .map(this::toDTO)
                .toList();
    }

    public List<String> getAllSpecies() {
        return petRepository.findAllSpecies();
    }

    @Transactional
    public void batchRegisterRequests(List<CreatePetRequest> requests) {
        for (CreatePetRequest request : requests) {
            create(request);
        }
    }

    @Transactional
    public void batchRegister(List<Pet> pets) {
        for (Pet p : pets) {
            petRepository.save(p);
        }
    }

    private Owner resolveOwner(Long ownerId) {
        if (ownerId == null) {
            return null;
        }
        return ownerRepository.findById(ownerId)
                .orElseThrow(() -> new IllegalArgumentException("Owner with ID " + ownerId + " was not found."));
    }

    private static String requireNonBlank(String value, String fieldName) {
        if (value == null || value.isBlank()) {
            throw new IllegalArgumentException(fieldName + " is required.");
        }
        return value.trim();
    }

    private static String trimOrNull(String value) {
        return value != null ? value.trim() : null;
    }

    private static Integer validateAge(Integer age) {
        if (age != null && age < 0) {
            throw new IllegalArgumentException("age must be zero or positive.");
        }
        return age;
    }
}
