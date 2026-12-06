package com.example.webdev2.controller;

import com.example.webdev2.dto.AppointmentDTO;
import com.example.webdev2.dto.BookAppointmentRequest;
import com.example.webdev2.dto.CompleteVisitRequest;
import com.example.webdev2.service.AppointmentService;
import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.servlet.support.ServletUriComponentsBuilder;

import java.net.URI;
import java.util.List;

/**
 * REST controller exposing clinic appointments and atomic visit workflows
 * under {@code /api/appointments}.
 */
@RestController
@Validated
@RequestMapping("/api/appointments")
public class AppointmentController {

    private final AppointmentService appointmentService;

    public AppointmentController(AppointmentService appointmentService) {
        this.appointmentService = appointmentService;
    }

    @GetMapping
    @PreAuthorize("@clinicAccessGuard.isManagerOrReader(authentication) or @clinicAccessGuard.isOwnerRole(authentication)")
    public ResponseEntity<List<AppointmentDTO>> getAllAppointments(Authentication authentication) {
        return ResponseEntity.ok(appointmentService.findAllScoped(authentication));
    }

    @GetMapping("/{id}")
    @PreAuthorize("@clinicAccessGuard.canReadAppointment(authentication, #id)")
    public ResponseEntity<AppointmentDTO> getAppointmentById(@PathVariable Long id) {
        return ResponseEntity.ok(appointmentService.findById(id));
    }

    @GetMapping("/pet/{petId}")
    @PreAuthorize("@clinicAccessGuard.canReadPet(authentication, #petId)")
    public ResponseEntity<List<AppointmentDTO>> getAppointmentsByPet(@PathVariable Long petId) {
        return ResponseEntity.ok(appointmentService.findByPetId(petId));
    }

    @PostMapping("/book")
    @PreAuthorize("@clinicAccessGuard.isManager(authentication)")
    public ResponseEntity<AppointmentDTO> bookAppointment(@Valid @RequestBody BookAppointmentRequest request) {
        AppointmentDTO created = appointmentService.bookAppointment(request);
        URI location = ServletUriComponentsBuilder.fromCurrentContextPath()
                .path("/api/appointments/{id}")
                .buildAndExpand(created.id())
                .toUri();
        return ResponseEntity.created(location).body(created);
    }

    @PostMapping("/{id}/complete-visit")
    @PreAuthorize("@clinicAccessGuard.isManager(authentication)")
    public ResponseEntity<AppointmentDTO> completeVisit(@PathVariable Long id,
                                                        @Valid @RequestBody CompleteVisitRequest request) {
        return ResponseEntity.ok(appointmentService.completeVisitWithVaccination(id, request));
    }

    @PatchMapping("/{id}/cancel")
    @PreAuthorize("@clinicAccessGuard.isManager(authentication)")
    public ResponseEntity<AppointmentDTO> cancelAppointment(@PathVariable Long id) {
        return ResponseEntity.ok(appointmentService.cancelAppointment(id));
    }
}
