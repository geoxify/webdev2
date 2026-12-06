package com.example.webdev2.repository;

import com.example.webdev2.model.ClinicUser;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

public interface ClinicUserRepository extends JpaRepository<ClinicUser, Long> {

    Optional<ClinicUser> findByUsernameIgnoreCase(String username);

    boolean existsByUsernameIgnoreCase(String username);
}
