package com.example.webdev2.repository;

import com.example.webdev2.model.Pet;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

import java.util.List;

/**
 * Spring Data JPA repository for {@link Pet} entities.
 */
public interface PetRepository extends JpaRepository<Pet, Long> {

    boolean existsByMicrochipNumberIgnoreCase(String microchipNumber);

    boolean existsByMicrochipNumberIgnoreCaseAndIdNot(String microchipNumber, Long id);

    List<Pet> findBySpeciesIgnoreCase(String species);

    List<Pet> findByNameContainingIgnoreCase(String keyword);

    @Query("SELECT DISTINCT p.species FROM Pet p")
    List<String> findAllSpecies();
}
