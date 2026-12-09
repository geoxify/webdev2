package com.example.webdev2.runner;

import com.example.webdev2.model.Pet;
import com.example.webdev2.repository.PetRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.CommandLineRunner;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

import java.util.List;

/**
 * Seeds initial veterinary clinic pet records on startup if the {@code pet} table is empty,
 * and logs {@code petRepository.findAll()} as a Task 1 smoke test.
 */
@Component
@ConditionalOnProperty(name = "app.seed.pets.enabled", havingValue = "true", matchIfMissing = true)
public class PetDataSeeder implements CommandLineRunner {

    private static final Logger log = LoggerFactory.getLogger(PetDataSeeder.class);

    private final PetRepository petRepository;

    public PetDataSeeder(PetRepository petRepository) {
        this.petRepository = petRepository;
    }

    @Override
    public void run(String... args) {
        if (petRepository.count() == 0) {
            List<Pet> seedPets = List.of(
                    new Pet("MC-2026-001", "Bantay", "Dog", "Aspin"),
                    new Pet("MC-2026-002", "Luna", "Cat", "Siamese"),
                    new Pet("MC-2026-003", "Milo", "Dog", "Golden Retriever"),
                    new Pet("MC-2026-004", "Coco", "Parrot", "African Grey"),
                    new Pet("MC-2026-005", "Max", "Dog", "Beagle"),
                    new Pet("MC-2026-006", "Bella", "Cat", "Persian")
            );
            petRepository.saveAll(seedPets);
            log.info("Seeded {} clinic pets into clinic database.", seedPets.size());
        }

        List<Pet> allPets = petRepository.findAll();
        log.info("Task 1 Smoke Test — petRepository.findAll() returned {} records: {}", allPets.size(), allPets);
    }
}
