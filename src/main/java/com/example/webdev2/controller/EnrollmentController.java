package com.example.webdev2.controller;

import com.example.webdev2.model.Enrollment;
import com.example.webdev2.service.EnrollmentService;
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

    public record EnrollmentRequest(Long studentId, Long courseId, String grade) {
    }

    public record EnrollmentResponse(Long id, Long studentId, Long courseId, LocalDate enrollmentDate, String grade) {
    }

    @PostMapping
    public ResponseEntity<EnrollmentResponse> enroll(@RequestBody EnrollmentRequest request) {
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
