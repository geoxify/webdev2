package com.example.webdev2.service;

import com.example.webdev2.dto.VeterinarianWorkloadDTO;
import com.example.webdev2.repository.VeterinarianRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

/**
 * Read-only reporting service for clinic workload summaries, restricted to
 * {@code ROLE_MANAGER} and {@code ROLE_READER}.
 * Delegates aggregation to a single SQL {@code LEFT JOIN ... GROUP BY} query aligned
 * with {@code vetclinic_db.v_veterinarian_workload}.
 */
@Service
@Transactional(readOnly = true)
public class ReportService {

    private final VeterinarianRepository veterinarianRepository;

    public ReportService(VeterinarianRepository veterinarianRepository) {
        this.veterinarianRepository = veterinarianRepository;
    }

    public List<VeterinarianWorkloadDTO> getVeterinarianWorkload() {
        return veterinarianRepository.findVeterinarianWorkload();
    }
}
