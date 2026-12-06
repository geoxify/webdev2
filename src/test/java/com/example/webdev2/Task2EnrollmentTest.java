package com.example.webdev2;

import com.example.webdev2.model.Course;
import com.example.webdev2.model.Enrollment;
import com.example.webdev2.model.Student;
import com.example.webdev2.repository.CourseRepository;
import com.example.webdev2.repository.EnrollmentRepository;
import com.example.webdev2.repository.StudentRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.context.WebApplicationContext;

import java.time.LocalDate;

import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@Transactional
@DisplayName("Task 2 Part 2 — Enrollment Association Entity & Duplicate Rejection")
class Task2EnrollmentTest {

    private static final Logger log = LoggerFactory.getLogger(Task2EnrollmentTest.class);

    @Autowired
    private WebApplicationContext context;

    @Autowired
    private StudentRepository studentRepository;

    @Autowired
    private CourseRepository courseRepository;

    @Autowired
    private EnrollmentRepository enrollmentRepository;

    private MockMvc mockMvc;

    @BeforeEach
    void setupMockMvc() {
        mockMvc = MockMvcBuilders.webAppContextSetup(context).build();
    }

    @Test
    @DisplayName("Enrollment persists grade & date and uk_student_course rejects duplicate")
    void testEnrollmentAndDuplicateConstraint() {
        Student student = studentRepository.save(new Student("2511028-T2", "Geoff Cariño"));
        Course course = courseRepository.save(new Course("WEBDEV2-T2", "Spring Data JPA"));

        Enrollment first = enrollmentRepository.saveAndFlush(
                new Enrollment(student, course, LocalDate.of(2026, 10, 13), "1.25"));
        assertNotNull(first.getId());
        assertEquals("1.25", first.getGrade());

        Enrollment duplicate = new Enrollment(student, course, LocalDate.of(2026, 10, 14), "1.00");
        DataIntegrityViolationException ex = assertThrows(DataIntegrityViolationException.class,
                () -> enrollmentRepository.saveAndFlush(duplicate));
        log.info("Task 2 duplicate enrollment rejected: {}", ex.getMessage());
    }

    @Test
    @DisplayName("POST /api/enrollments returns 201 Created then 409 Conflict on duplicate")
    void testEnrollmentEndpointRejectsDuplicateWith409() throws Exception {
        Student student = studentRepository.save(new Student("2511028-API", "Geoff Cariño"));
        Course course = courseRepository.save(new Course("INFOMAN1-API", "Database Modeling"));

        String payload = """
                {"studentId": %d, "courseId": %d, "grade": "1.00"}
                """.formatted(student.getId(), course.getId());

        mockMvc.perform(post("/api/enrollments")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(payload))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.grade").value("1.00"))
                .andExpect(jsonPath("$.studentId").value(student.getId()))
                .andExpect(jsonPath("$.courseId").value(course.getId()));

        mockMvc.perform(post("/api/enrollments")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(payload))
                .andExpect(status().isConflict());
    }
}
