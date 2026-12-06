package com.example.webdev2.controller;

import com.example.webdev2.dto.CreatePetRequest;
import com.example.webdev2.dto.PetDTO;
import com.example.webdev2.dto.UpdatePetRequest;
import com.example.webdev2.dto.VaccinationRecordDTO;
import com.example.webdev2.service.PetService;
import jakarta.validation.Valid;
import org.springframework.data.domain.Page;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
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
    public ResponseEntity<Page<PetDTO>> getAllPets(
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size,
            @RequestParam(defaultValue = "id") String sort,
            @RequestParam(defaultValue = "asc") String direction,
            @RequestParam(required = false) String species) {
        return ResponseEntity.ok(petService.findAll(page, size, sort, direction, species));
    }

    @GetMapping("/{id}")
    public ResponseEntity<PetDTO> getPetById(@PathVariable Long id) {
        return ResponseEntity.ok(petService.findById(id));
    }

    @GetMapping("/{id}/vaccinations")
    public ResponseEntity<List<VaccinationRecordDTO>> getPetVaccinations(@PathVariable Long id) {
        return ResponseEntity.ok(petService.findVaccinationsByPetId(id));
    }

    @PostMapping
    public ResponseEntity<PetDTO> createPet(@Valid @RequestBody CreatePetRequest request) {
        PetDTO created = petService.create(request);
        URI location = ServletUriComponentsBuilder.fromCurrentRequest()
                .path("/{id}")
                .buildAndExpand(created.getId())
                .toUri();
        return ResponseEntity.created(location).body(created);
    }

    @PutMapping("/{id}")
    public ResponseEntity<PetDTO> updatePet(@PathVariable Long id,
                                            @Valid @RequestBody UpdatePetRequest request) {
        return ResponseEntity.ok(petService.update(id, request));
    }

    @PatchMapping("/{id}")
    public ResponseEntity<PetDTO> patchPet(@PathVariable Long id,
                                           @Valid @RequestBody UpdatePetRequest request) {
        return ResponseEntity.ok(petService.patch(id, request));
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<Void> deletePet(@PathVariable Long id) {
        petService.deleteById(id);
        return ResponseEntity.noContent().build();
    }

    @GetMapping("/species")
    public ResponseEntity<List<PetDTO>> getPetsBySpecies(@RequestParam String name) {
        return ResponseEntity.ok(petService.getPetsBySpecies(name));
    }

    @GetMapping("/search")
    public ResponseEntity<List<PetDTO>> searchPetsByName(@RequestParam String keyword) {
        return ResponseEntity.ok(petService.searchPetsByName(keyword));
    }

    @GetMapping("/species-list")
    public ResponseEntity<List<String>> getAllSpecies() {
        return ResponseEntity.ok(petService.getAllSpecies());
    }

    @PostMapping("/batch")
    public ResponseEntity<String> batchRegister(@Valid @RequestBody List<CreatePetRequest> requests) {
        petService.batchRegisterRequests(requests);
        return ResponseEntity.status(HttpStatus.CREATED)
                .body("Batch registered " + requests.size() + " pets.");
    }
}
