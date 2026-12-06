package com.example.webdev2;

import com.example.webdev2.model.Pet;
import com.example.webdev2.repository.PetRepository;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

@SpringBootTest
@DisplayName("Pet Repository Smoke Tests")
class PetRepositoryTest {

    @Autowired
    private PetRepository petRepository;

    @Test
    @DisplayName("findAll() returns pre-seeded clinic pets without custom SQL")
    void testFindAllReturnsSeededPets() {
        List<Pet> pets = petRepository.findAll();
        assertFalse(pets.isEmpty(), "Expected seeded pets from PetDataSeeder");
        assertTrue(pets.size() >= 6);
    }

    @Test
    @Transactional
    @DisplayName("save() and deleteById() persist and remove a Pet via JpaRepository")
    void testSaveAndDeleteById() {
        Pet saved = petRepository.save(new Pet("MC-TEST-999", "Shadow", "Cat", "Tabby"));
        assertNotNull(saved.getId());
        assertTrue(petRepository.findById(saved.getId()).isPresent());

        petRepository.deleteById(saved.getId());
        assertFalse(petRepository.findById(saved.getId()).isPresent());
    }
}
