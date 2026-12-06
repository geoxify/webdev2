package com.example.webdev2.repository;

import com.example.webdev2.model.Owner;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface OwnerRepository extends JpaRepository<Owner, Long> {

    @EntityGraph(attributePaths = "pets")
    List<Owner> findAllByOrderByIdAsc();

    @EntityGraph(attributePaths = "pets")
    Optional<Owner> findWithPetsById(Long id);

    @EntityGraph(attributePaths = "pets")
    List<Owner> findByIdOrderByIdAsc(Long id);
}
