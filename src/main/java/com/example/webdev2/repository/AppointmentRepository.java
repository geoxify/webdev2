package com.example.webdev2.repository;

import com.example.webdev2.model.Appointment;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;

public interface AppointmentRepository extends JpaRepository<Appointment, Long> {

    @Query("SELECT a FROM Appointment a JOIN FETCH a.pet p LEFT JOIN FETCH p.owner JOIN FETCH a.veterinarian ORDER BY a.appointmentDate ASC")
    List<Appointment> findAllWithDetails();

    @Query("SELECT a FROM Appointment a JOIN FETCH a.pet p LEFT JOIN FETCH p.owner JOIN FETCH a.veterinarian WHERE a.id = :id")
    Optional<Appointment> findByIdWithDetails(@Param("id") Long id);

    @Query("SELECT a FROM Appointment a JOIN FETCH a.pet p LEFT JOIN FETCH p.owner JOIN FETCH a.veterinarian WHERE p.id = :petId ORDER BY a.appointmentDate DESC")
    List<Appointment> findByPetIdWithDetails(@Param("petId") Long petId);
}
