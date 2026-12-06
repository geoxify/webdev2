package com.example.webdev2;

import com.example.webdev2.model.Pet;
import com.example.webdev2.repository.PetRepository;
import com.example.webdev2.service.PetService;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.dao.DataIntegrityViolationException;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

@SpringBootTest
@DisplayName("Pet Batch Transaction Rollback Tests")
class PetBatchTransactionTest {

    @Autowired
    private PetService petService;

    @Autowired
    private PetRepository petRepository;

    @Test
    @DisplayName("batchRegister rolls back all writes when second pet violates unique microchipNumber")
    void testBatchRegisterRollsBackOnDuplicateMicrochip() {
        long countBefore = petRepository.count();

        Pet first = new Pet("MC-BATCH-ROLLBACK", "Bruno", "Dog", "Beagle");
        Pet second = new Pet("MC-BATCH-ROLLBACK", "DuplicateBruno", "Dog", "Beagle");

        assertThrows(DataIntegrityViolationException.class,
                () -> petService.batchRegister(List.of(first, second)));

        long countAfter = petRepository.count();
        assertEquals(countBefore, countAfter, "First pet must be rolled back when second insert fails");
        assertTrue(petRepository.findByNameContainingIgnoreCase("Bruno").isEmpty(),
                "No pet from failed batch should exist in database");
    }
}
