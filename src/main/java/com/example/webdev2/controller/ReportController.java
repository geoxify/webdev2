package com.example.webdev2.controller;

import com.example.webdev2.dto.VeterinarianWorkloadDTO;
import com.example.webdev2.service.ReportService;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/**
 * REST controller exposing read-only clinic operational reports under {@code /api/reports}.
 */
@RestController
@RequestMapping("/api/reports")
public class ReportController {

    private final ReportService reportService;

    public ReportController(ReportService reportService) {
        this.reportService = reportService;
    }

    @GetMapping("/workload")
    @PreAuthorize("@clinicAccessGuard.isManagerOrReader(authentication)")
    public ResponseEntity<List<VeterinarianWorkloadDTO>> getVeterinarianWorkload() {
        return ResponseEntity.ok(reportService.getVeterinarianWorkload());
    }
}
