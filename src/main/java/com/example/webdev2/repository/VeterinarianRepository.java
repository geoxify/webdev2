package com.example.webdev2.repository;

import com.example.webdev2.dto.VeterinarianWorkloadDTO;
import com.example.webdev2.model.Veterinarian;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;

public interface VeterinarianRepository extends JpaRepository<Veterinarian, Long> {

    List<Veterinarian> findAllByOrderByIdAsc();

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT v FROM Veterinarian v WHERE v.id = :id")
    Optional<Veterinarian> findByIdForUpdate(@Param("id") Long id);

    @Query("""
            SELECT new com.example.webdev2.dto.VeterinarianWorkloadDTO(
                v.id,
                CONCAT(v.firstName, ' ', v.lastName),
                v.specialization,
                v.licenseNumber,
                COUNT(a.id),
                COALESCE(SUM(CASE WHEN a.status = 'SCHEDULED' THEN 1L ELSE 0L END), 0L),
                COALESCE(SUM(CASE WHEN a.status <> 'CANCELLED' THEN a.consultationFee ELSE CAST(0.00 AS BIGDECIMAL) END), CAST(0.00 AS BIGDECIMAL))
            )
            FROM Veterinarian v
            LEFT JOIN v.appointments a
            GROUP BY v.id, v.firstName, v.lastName, v.specialization, v.licenseNumber
            ORDER BY v.id ASC
            """)
    List<VeterinarianWorkloadDTO> findVeterinarianWorkload();
}
