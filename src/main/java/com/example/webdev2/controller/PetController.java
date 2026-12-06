package com.example.webdev2.controller;

import com.example.webdev2.model.Pet;
import com.example.webdev2.service.PetService;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;

/**
 * REST controller exposing CRUD endpoints for clinic pets under {@code /api/pets}.
 */
@RestController
@RequestMapping("/api/pets")
public class PetController {

    private final PetService petService;

    public PetController(PetService petService) {
        this.petService = petService;
    }

    @PostMapping
    public ResponseEntity<Pet> registerPet(@RequestBody Pet pet) {
        Pet created = petService.registerPet(pet);
        return ResponseEntity.status(HttpStatus.CREATED).body(created);
    }

    @GetMapping
    public ResponseEntity<List<Pet>> getAllPets() {
        return ResponseEntity.ok(petService.getAllPets());
    }

    @GetMapping("/{id}")
    public ResponseEntity<Pet> getPetById(@PathVariable Long id) {
        return ResponseEntity.ok(petService.getPetById(id));
    }

    @PutMapping("/{id}")
    public ResponseEntity<Pet> updatePet(@PathVariable Long id, @RequestBody Pet pet) {
        return ResponseEntity.ok(petService.updatePet(id, pet));
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<Void> removePet(@PathVariable Long id) {
        petService.removePet(id);
        return ResponseEntity.noContent().build();
    }

    @GetMapping("/species")
    public ResponseEntity<List<Pet>> getPetsBySpecies(@RequestParam String name) {
        return ResponseEntity.ok(petService.getPetsBySpecies(name));
    }

    @GetMapping("/search")
    public ResponseEntity<List<Pet>> searchPetsByName(@RequestParam String keyword) {
        return ResponseEntity.ok(petService.searchPetsByName(keyword));
    }

    @GetMapping("/species-list")
    public ResponseEntity<List<String>> getAllSpecies() {
        return ResponseEntity.ok(petService.getAllSpecies());
    }

    @PostMapping("/batch")
    public ResponseEntity<String> batchRegister(@RequestBody List<Pet> pets) {
        petService.batchRegister(pets);
        return ResponseEntity.status(HttpStatus.CREATED)
                .body("Batch registered " + pets.size() + " pets.");
    }
}
