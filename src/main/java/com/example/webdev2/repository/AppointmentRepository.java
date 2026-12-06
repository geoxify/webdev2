package com.example.webdev2.repository;

import com.example.webdev2.model.Appointment;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

public interface AppointmentRepository extends JpaRepository<Appointment, Long> {

    @Query("SELECT a FROM Appointment a JOIN FETCH a.pet p LEFT JOIN FETCH p.owner JOIN FETCH a.veterinarian ORDER BY a.appointmentDate ASC")
    List<Appointment> findAllWithDetails();

    @Query("SELECT a FROM Appointment a JOIN FETCH a.pet p LEFT JOIN FETCH p.owner JOIN FETCH a.veterinarian WHERE a.id = :id")
    Optional<Appointment> findByIdWithDetails(@Param("id") Long id);

    @Query("SELECT a FROM Appointment a JOIN FETCH a.pet p LEFT JOIN FETCH p.owner JOIN FETCH a.veterinarian WHERE p.id = :petId ORDER BY a.appointmentDate DESC")
    List<Appointment> findByPetIdWithDetails(@Param("petId") Long petId);

    @Query("SELECT a FROM Appointment a JOIN FETCH a.pet p LEFT JOIN FETCH p.owner o JOIN FETCH a.veterinarian WHERE o.id = :ownerId ORDER BY a.appointmentDate ASC")
    List<Appointment> findByOwnerIdWithDetails(@Param("ownerId") Long ownerId);

    boolean existsByIdAndPetOwnerId(Long id, Long ownerId);

    boolean existsByPetId(Long petId);

    boolean existsByVeterinarianIdAndAppointmentDateAndStatus(Long veterinarianId, LocalDateTime appointmentDate, String status);

    @Query("SELECT COUNT(a) FROM Appointment a WHERE a.veterinarian.id = :vetId AND a.status = 'SCHEDULED' AND a.appointmentDate >= :dayStart AND a.appointmentDate < :dayEnd")
    long countScheduledForVetInWindow(@Param("vetId") Long vetId,
                                      @Param("dayStart") LocalDateTime dayStart,
                                      @Param("dayEnd") LocalDateTime dayEnd);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT a FROM Appointment a JOIN FETCH a.pet p LEFT JOIN FETCH p.owner JOIN FETCH a.veterinarian WHERE a.id = :id")
    Optional<Appointment> findByIdForUpdate(@Param("id") Long id);

    @Modifying(clearAutomatically = true, flushAutomatically = true)
    @Query("UPDATE Appointment a SET a.status = 'COMPLETED', a.consultationFee = a.consultationFee + :surcharge WHERE a.id = :id AND a.status = 'SCHEDULED'")
    int markCompletedWithSurcharge(@Param("id") Long id, @Param("surcharge") BigDecimal surcharge);
}
