package com.example.webdev2.controller;

import com.example.webdev2.dto.VeterinarianDTO;
import com.example.webdev2.service.VeterinarianService;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/**
 * REST controller exposing clinic veterinarians under {@code /api/veterinarians}.
 */
@RestController
@RequestMapping("/api/veterinarians")
public class VeterinarianController {

    private final VeterinarianService veterinarianService;

    public VeterinarianController(VeterinarianService veterinarianService) {
        this.veterinarianService = veterinarianService;
    }

    @GetMapping
    public ResponseEntity<List<VeterinarianDTO>> getAllVeterinarians() {
        return ResponseEntity.ok(veterinarianService.findAll());
    }
}
