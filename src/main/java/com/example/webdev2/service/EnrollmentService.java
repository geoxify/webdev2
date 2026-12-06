package com.example.webdev2.service;

import com.example.webdev2.model.Course;
import com.example.webdev2.model.Enrollment;
import com.example.webdev2.model.Student;
import com.example.webdev2.repository.CourseRepository;
import com.example.webdev2.repository.EnrollmentRepository;
import com.example.webdev2.repository.StudentRepository;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.time.LocalDate;

@Service
public class EnrollmentService {

    private final StudentRepository studentRepository;
    private final CourseRepository courseRepository;
    private final EnrollmentRepository enrollmentRepository;

    public EnrollmentService(StudentRepository studentRepository,
                             CourseRepository courseRepository,
                             EnrollmentRepository enrollmentRepository) {
        this.studentRepository = studentRepository;
        this.courseRepository = courseRepository;
        this.enrollmentRepository = enrollmentRepository;
    }

    @Transactional
    public Enrollment enroll(Long studentId, Long courseId, String grade) {
        Student student = studentRepository.findById(studentId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Student not found: " + studentId));
        Course course = courseRepository.findById(courseId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Course not found: " + courseId));

        Enrollment enrollment = new Enrollment(student, course, LocalDate.now(), grade);
        student.getEnrollments().add(enrollment);
        course.getEnrollments().add(enrollment);
        try {
            return enrollmentRepository.saveAndFlush(enrollment);
        } catch (DataIntegrityViolationException ex) {
            throw new ResponseStatusException(
                    HttpStatus.CONFLICT,
                    "Student " + studentId + " is already enrolled in course " + courseId,
                    ex
            );
        }
    }
}
