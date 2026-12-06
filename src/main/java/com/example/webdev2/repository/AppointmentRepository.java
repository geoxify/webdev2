package com.example.webdev2.repository;

import com.example.webdev2.model.Appointment;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

import java.util.List;

public interface AppointmentRepository extends JpaRepository<Appointment, Long> {

    @Query("SELECT a FROM Appointment a JOIN FETCH a.pet p JOIN FETCH p.owner JOIN FETCH a.veterinarian")
    List<Appointment> findAllWithDetails();
}
