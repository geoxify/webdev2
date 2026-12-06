package com.example.webdev2.service;

import com.example.webdev2.dto.CreatePetRequest;
import com.example.webdev2.dto.PetDTO;
import com.example.webdev2.dto.PutPetRequest;
import com.example.webdev2.dto.UpdatePetRequest;
import com.example.webdev2.dto.VaccinationRecordDTO;
import com.example.webdev2.exception.DuplicateMicrochipException;
import com.example.webdev2.exception.ResourceConflictException;
import com.example.webdev2.exception.ResourceNotFoundException;
import com.example.webdev2.model.Owner;
import com.example.webdev2.model.Pet;
import com.example.webdev2.repository.AppointmentRepository;
import com.example.webdev2.repository.OwnerRepository;
import com.example.webdev2.repository.PetRepository;
import com.example.webdev2.repository.VaccinationRecordRepository;
import com.example.webdev2.security.ClinicAccessGuard;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Set;

/**
 * Service layer for veterinary clinic pets. Handles business validation, uniqueness checks,
 * pagination/filtering, persistence, and entity-to-DTO mapping so JPA entities never cross
 * into REST controller responses.
 */
@Service
@Transactional(readOnly = true)
public class PetService {

    public static final int MAX_PAGE_SIZE = 100;
    private static final Set<String> ALLOWED_SORT_FIELDS = Set.of(
            "id", "microchipNumber", "name", "species", "breed", "age"
    );

    private final PetRepository petRepository;
    private final OwnerRepository ownerRepository;
    private final VaccinationRecordRepository vaccinationRecordRepository;
    private final AppointmentRepository appointmentRepository;
    private final ClinicAccessGuard clinicAccessGuard;

    public PetService(PetRepository petRepository,
                      OwnerRepository ownerRepository,
                      VaccinationRecordRepository vaccinationRecordRepository,
                      AppointmentRepository appointmentRepository,
                      ClinicAccessGuard clinicAccessGuard) {
        this.petRepository = petRepository;
        this.ownerRepository = ownerRepository;
        this.vaccinationRecordRepository = vaccinationRecordRepository;
        this.appointmentRepository = appointmentRepository;
        this.clinicAccessGuard = clinicAccessGuard;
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

    public Page<PetDTO> findAll(int page, int size, String sort, String direction, String species) {
        return findAllScoped(page, size, sort, direction, species, null);
    }

    public Page<PetDTO> findAllScoped(int page, int size, String sort, String direction, String species, Authentication auth) {
        int safePage = Math.max(0, page);
        int cappedSize = Math.max(1, Math.min(size, MAX_PAGE_SIZE));

        String sortField = (sort == null || sort.isBlank()) ? "id" : sort.trim();
        String effectiveDirection = (direction == null || direction.isBlank()) ? "asc" : direction.trim();

        // Support Spring-style "?sort=name,asc" in addition to "?sort=name&direction=asc".
        if (sortField.contains(",")) {
            String[] parts = sortField.split(",", 2);
            sortField = parts[0].trim();
            if (parts.length > 1 && !parts[1].isBlank()) {
                effectiveDirection = parts[1].trim();
            }
        }

        if (!ALLOWED_SORT_FIELDS.contains(sortField)) {
            throw new IllegalArgumentException(
                    "Invalid sort field '" + sortField + "'. Allowed fields: " + ALLOWED_SORT_FIELDS);
        }

        Sort.Direction sortDirection = Sort.Direction.fromString(effectiveDirection);
        Pageable pageable = PageRequest.of(safePage, cappedSize, Sort.by(sortDirection, sortField));

        if (auth != null && clinicAccessGuard.isOwnerRole(auth) && !clinicAccessGuard.isManagerOrReader(auth)) {
            Long ownerId = clinicAccessGuard.getAuthenticatedOwnerId(auth);
            if (ownerId == null) {
                return Page.empty(pageable);
            }
            if (species != null && !species.isBlank()) {
                return petRepository.findByOwnerIdAndSpeciesIgnoreCase(ownerId, species.trim(), pageable).map(this::toDTO);
            }
            return petRepository.findByOwnerId(ownerId, pageable).map(this::toDTO);
        }

        if (species != null && !species.isBlank()) {
            return petRepository.findBySpeciesIgnoreCase(species.trim(), pageable).map(this::toDTO);
        }
        return petRepository.findAll(pageable).map(this::toDTO);
    }

    public PetDTO findById(Long id) {
        Pet pet = petRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Pet", id));
        return toDTO(pet);
    }

    @Transactional
    public PetDTO create(CreatePetRequest request) {
        if (request == null) {
            throw new IllegalArgumentException("Request body is required.");
        }
        String microchip = requireMinTrimmedLength(request.getMicrochipNumber(), "microchipNumber", 3);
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
    public PetDTO update(Long id, PutPetRequest request) {
        if (request == null) {
            throw new IllegalArgumentException("Request body is required.");
        }
        return applyFullUpdate(
                id,
                request.getMicrochipNumber(),
                request.getName(),
                request.getSpecies(),
                request.getBreed(),
                request.getAge(),
                request.getOwnerId()
        );
    }

    @Transactional
    public PetDTO update(Long id, UpdatePetRequest request) {
        if (request == null) {
            throw new IllegalArgumentException("Request body is required.");
        }
        return applyFullUpdate(
                id,
                request.getMicrochipNumber(),
                request.getName(),
                request.getSpecies(),
                request.getBreed(),
                request.getAge(),
                request.getOwnerId()
        );
    }

    private PetDTO applyFullUpdate(Long id,
                                   String rawMicrochip,
                                   String rawName,
                                   String rawSpecies,
                                   String rawBreed,
                                   Integer rawAge,
                                   Long ownerId) {
        Pet current = petRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Pet", id));

        String microchip = requireMinTrimmedLength(rawMicrochip, "microchipNumber", 3);
        if (petRepository.existsByMicrochipNumberIgnoreCaseAndIdNot(microchip, id)) {
            throw new DuplicateMicrochipException(microchip);
        }

        current.setMicrochipNumber(microchip);
        current.setName(requireNonBlank(rawName, "name"));
        current.setSpecies(requireNonBlank(rawSpecies, "species"));
        current.setBreed(trimOrNull(rawBreed));
        current.setAge(validateAge(rawAge));
        current.setOwner(resolveOwner(ownerId));

        return toDTO(petRepository.save(current));
    }

    @Transactional
    public PetDTO patch(Long id, UpdatePetRequest request) {
        return patch(id, request, null);
    }

    @Transactional
    public PetDTO patch(Long id, UpdatePetRequest request, Authentication auth) {
        Pet current = petRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Pet", id));
        if (request == null) {
            throw new IllegalArgumentException("Request body is required.");
        }

        boolean isOwnerOnly = auth != null
                && clinicAccessGuard.isOwnerRole(auth)
                && !clinicAccessGuard.isManager(auth);
        if (isOwnerOnly) {
            Long principalOwnerId = clinicAccessGuard.getAuthenticatedOwnerId(auth);
            if (request.getOwnerId() != null && !request.getOwnerId().equals(principalOwnerId)) {
                throw new AccessDeniedException("Pet owners cannot reassign a pet to another owner.");
            }
        }

        if (request.getMicrochipNumber() != null) {
            String microchip = requireMinTrimmedLength(request.getMicrochipNumber(), "microchipNumber", 3);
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

        return toDTO(petRepository.save(current));
    }

    @Transactional
    public void deleteById(Long id) {
        Pet pet = petRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Pet", id));
        if (appointmentRepository.existsByPetId(id)) {
            throw new ResourceConflictException(
                    "Cannot delete Pet #" + id + " (" + pet.getName()
                    + ") because it has existing clinic appointment history.");
        }
        petRepository.delete(pet);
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

    public List<String> getAllSpeciesScoped(Authentication auth) {
        if (auth != null && clinicAccessGuard.isOwnerRole(auth) && !clinicAccessGuard.isManagerOrReader(auth)) {
            Long ownerId = clinicAccessGuard.getAuthenticatedOwnerId(auth);
            return ownerId != null ? petRepository.findAllSpeciesByOwnerId(ownerId) : List.of();
        }
        return petRepository.findAllSpecies();
    }

    public List<VaccinationRecordDTO> findVaccinationsByPetId(Long petId) {
        if (!petRepository.existsById(petId)) {
            throw new ResourceNotFoundException("Pet", petId);
        }
        return vaccinationRecordRepository.findByPetId(petId).stream()
                .map(record -> new VaccinationRecordDTO(
                        record.getId(),
                        record.getVaccineName(),
                        record.getVaccinationDate(),
                        petId
                ))
                .toList();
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
                .orElseThrow(() -> new ResourceNotFoundException("Owner", ownerId));
    }

    private static String requireNonBlank(String value, String fieldName) {
        if (value == null || value.isBlank()) {
            throw new IllegalArgumentException(fieldName + " is required.");
        }
        return value.trim();
    }

    private static String requireMinTrimmedLength(String value, String fieldName, int minLength) {
        String trimmed = requireNonBlank(value, fieldName);
        if (trimmed.length() < minLength) {
            throw new IllegalArgumentException(fieldName + " must contain at least " + minLength + " non-whitespace characters.");
        }
        return trimmed;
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
