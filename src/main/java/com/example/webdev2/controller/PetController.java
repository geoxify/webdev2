package com.example.webdev2.controller;

import com.example.webdev2.dto.CreatePetRequest;
import com.example.webdev2.dto.PetDTO;
import com.example.webdev2.dto.PutPetRequest;
import com.example.webdev2.dto.UpdatePetRequest;
import com.example.webdev2.dto.VaccinationRecordDTO;
import com.example.webdev2.service.PetService;
import jakarta.validation.Valid;
import org.springframework.data.domain.Page;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.support.ServletUriComponentsBuilder;

import java.net.URI;
import java.util.List;

/**
 * REST controller exposing DTO-backed CRUD endpoints for clinic pets under {@code /api/pets}.
 * No JPA entity types appear in any request or response signature.
 */
@RestController
@Validated
@RequestMapping("/api/pets")
public class PetController {

    private final PetService petService;

    public PetController(PetService petService) {
        this.petService = petService;
    }

    @GetMapping
    @PreAuthorize("@clinicAccessGuard.isManagerOrReader(authentication) or @clinicAccessGuard.isOwnerRole(authentication)")
    public ResponseEntity<Page<PetDTO>> getAllPets(
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size,
            @RequestParam(defaultValue = "id") String sort,
            @RequestParam(defaultValue = "asc") String direction,
            @RequestParam(required = false) String species,
            Authentication authentication) {
        if (authentication == null) {
            return ResponseEntity.ok(petService.findAll(page, size, sort, direction, species));
        }
        return ResponseEntity.ok(petService.findAllScoped(page, size, sort, direction, species, authentication));
    }

    @GetMapping("/{id}")
    @PreAuthorize("@clinicAccessGuard.canReadPet(authentication, #id)")
    public ResponseEntity<PetDTO> getPetById(@PathVariable Long id) {
        return ResponseEntity.ok(petService.findById(id));
    }

    @GetMapping("/{id}/vaccinations")
    @PreAuthorize("@clinicAccessGuard.canReadPet(authentication, #id)")
    public ResponseEntity<List<VaccinationRecordDTO>> getPetVaccinations(@PathVariable Long id) {
        return ResponseEntity.ok(petService.findVaccinationsByPetId(id));
    }

    @PostMapping
    @PreAuthorize("@clinicAccessGuard.isManager(authentication)")
    public ResponseEntity<PetDTO> createPet(@Valid @RequestBody CreatePetRequest request) {
        PetDTO created = petService.create(request);
        URI location = ServletUriComponentsBuilder.fromCurrentRequest()
                .path("/{id}")
                .buildAndExpand(created.getId())
                .toUri();
        return ResponseEntity.created(location).body(created);
    }

    @PutMapping("/{id}")
    @PreAuthorize("@clinicAccessGuard.isManager(authentication)")
    public ResponseEntity<PetDTO> updatePet(@PathVariable Long id,
                                            @Valid @RequestBody PutPetRequest request) {
        return ResponseEntity.ok(petService.update(id, request));
    }

    @PatchMapping("/{id}")
    @PreAuthorize("@clinicAccessGuard.canModifyPet(authentication, #id)")
    public ResponseEntity<PetDTO> patchPet(@PathVariable Long id,
                                           @Valid @RequestBody UpdatePetRequest request,
                                           Authentication authentication) {
        return ResponseEntity.ok(petService.patch(id, request, authentication));
    }

    @DeleteMapping("/{id}")
    @PreAuthorize("@clinicAccessGuard.isManager(authentication)")
    public ResponseEntity<Void> deletePet(@PathVariable Long id) {
        petService.deleteById(id);
        return ResponseEntity.noContent().build();
    }

    @GetMapping("/species")
    @PreAuthorize("@clinicAccessGuard.isManagerOrReader(authentication)")
    public ResponseEntity<List<PetDTO>> getPetsBySpecies(@RequestParam String name) {
        return ResponseEntity.ok(petService.getPetsBySpecies(name));
    }

    @GetMapping("/search")
    @PreAuthorize("@clinicAccessGuard.isManagerOrReader(authentication)")
    public ResponseEntity<List<PetDTO>> searchPetsByName(@RequestParam String keyword) {
        return ResponseEntity.ok(petService.searchPetsByName(keyword));
    }

    @GetMapping("/species-list")
    @PreAuthorize("@clinicAccessGuard.isManagerOrReader(authentication) or @clinicAccessGuard.isOwnerRole(authentication)")
    public ResponseEntity<List<String>> getAllSpecies(Authentication authentication) {
        return ResponseEntity.ok(petService.getAllSpeciesScoped(authentication));
    }

    @PostMapping("/batch")
    @PreAuthorize("@clinicAccessGuard.isManager(authentication)")
    public ResponseEntity<String> batchRegister(@Valid @RequestBody List<CreatePetRequest> requests) {
        petService.batchRegisterRequests(requests);
        return ResponseEntity.status(HttpStatus.CREATED)
                .body("Batch registered " + requests.size() + " pets.");
    }
}
