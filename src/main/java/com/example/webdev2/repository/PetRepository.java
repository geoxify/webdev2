package com.example.webdev2.repository;

import com.example.webdev2.model.Pet;
import org.springframework.data.jpa.repository.JpaRepository;

/**
 * Spring Data JPA repository for {@link Pet} entities.
 */
public interface PetRepository extends JpaRepository<Pet, Long> {
}
