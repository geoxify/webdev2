package com.example.webdev2.controller;

import com.example.webdev2.model.Enrollment;
import com.example.webdev2.service.EnrollmentService;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.time.LocalDate;

@RestController
@RequestMapping("/api/enrollments")
public class EnrollmentController {

    private final EnrollmentService enrollmentService;

    public EnrollmentController(EnrollmentService enrollmentService) {
        this.enrollmentService = enrollmentService;
    }

    public record EnrollmentRequest(
            @NotNull(message = "studentId is required")
            @Min(value = 1, message = "studentId must be a positive ID")
            Long studentId,
            @NotNull(message = "courseId is required")
            @Min(value = 1, message = "courseId must be a positive ID")
            Long courseId,
            @Size(max = 10, message = "grade must not exceed 10 characters")
            String grade) {
    }

    public record EnrollmentResponse(Long id, Long studentId, Long courseId, LocalDate enrollmentDate, String grade) {
    }

    @PostMapping
    public ResponseEntity<EnrollmentResponse> enroll(@Valid @RequestBody EnrollmentRequest request) {
        Enrollment saved = enrollmentService.enroll(request.studentId(), request.courseId(), request.grade());
        EnrollmentResponse body = new EnrollmentResponse(
                saved.getId(),
                saved.getStudent().getId(),
                saved.getCourse().getId(),
                saved.getEnrollmentDate(),
                saved.getGrade()
        );
        return ResponseEntity.status(HttpStatus.CREATED).body(body);
    }
}
