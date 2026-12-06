package com.example.webdev2;

import com.example.webdev2.model.Course;
import com.example.webdev2.model.Department;
import com.example.webdev2.model.Employee;
import com.example.webdev2.model.Enrollment;
import com.example.webdev2.model.Student;
import com.example.webdev2.repository.CourseRepository;
import com.example.webdev2.repository.DepartmentRepository;
import com.example.webdev2.repository.EmployeeRepository;
import com.example.webdev2.repository.EnrollmentRepository;
import com.example.webdev2.repository.StudentRepository;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.transaction.support.TransactionTemplate;

import java.time.LocalDate;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

@SpringBootTest
@DisplayName("Task 4 — Cascade (PERSIST/MERGE vs REMOVE) and orphanRemoval")
class Task4CascadeOrphanTest {

    private static final Logger log = LoggerFactory.getLogger(Task4CascadeOrphanTest.class);

    @Autowired
    private DepartmentRepository departmentRepository;

    @Autowired
    private EmployeeRepository employeeRepository;

    @Autowired
    private StudentRepository studentRepository;

    @Autowired
    private CourseRepository courseRepository;

    @Autowired
    private EnrollmentRepository enrollmentRepository;

    @Autowired
    private TransactionTemplate transactionTemplate;

    @Test
    @DisplayName("Safe composition: PERSIST cascades save and orphanRemoval deletes removed Employee")
    void testSafeCompositionOrphanRemoval() {
        Long deptId = transactionTemplate.execute(status -> {
            Department dept = new Department("Radiology Lab T4", "Floor 2");
            dept.addEmployee(new Employee("Elena Cruz", "Radiologist", "elena.t4@vetclinic.local"));
            dept.addEmployee(new Employee("Ben Lopez", "Technician", "ben.t4@vetclinic.local"));
            return departmentRepository.save(dept).getId();
        });

        List<Employee> before = employeeRepository.findAll();
        log.info("Task 4(a) BEFORE removeEmployee — departments={}, employees={}",
                departmentRepository.count(), before);
        assertEquals(2, before.size());

        transactionTemplate.executeWithoutResult(status -> {
            Department dept = departmentRepository.findById(deptId).orElseThrow();
            Employee toRemove = dept.getEmployees().stream()
                    .filter(e -> "ben.t4@vetclinic.local".equals(e.getEmail()))
                    .findFirst()
                    .orElseThrow();
            dept.removeEmployee(toRemove);
            departmentRepository.save(dept);
        });

        List<Employee> after = employeeRepository.findAll();
        log.info("Task 4(a) AFTER removeEmployee — departments={}, employees={}",
                departmentRepository.count(), after);
        assertEquals(1, departmentRepository.count());
        assertEquals(1, after.size());
        assertEquals("elena.t4@vetclinic.local", after.get(0).getEmail());

        // Cleanup
        transactionTemplate.executeWithoutResult(status -> departmentRepository.deleteById(deptId));
    }

    @Test
    @DisplayName("Shared reference: deleting one Student leaves shared Course and other Student intact")
    void testSharedCourseSurvivesStudentDelete() {
        Long[] ids = transactionTemplate.execute(status -> {
            Course sharedCourse = courseRepository.save(new Course("WEBDEV2-T4", "JPA Relationships"));
            Student s1 = studentRepository.save(new Student("2511028-S1", "Geoff Student1"));
            Student s2 = studentRepository.save(new Student("2511028-S2", "Maria Student2"));

            Enrollment e1 = new Enrollment(s1, sharedCourse, LocalDate.now(), "1.25");
            Enrollment e2 = new Enrollment(s2, sharedCourse, LocalDate.now(), "1.50");
            s1.getEnrollments().add(e1);
            s2.getEnrollments().add(e2);
            enrollmentRepository.saveAll(List.of(e1, e2));

            return new Long[]{sharedCourse.getId(), s1.getId(), s2.getId()};
        });

        Long courseId = ids[0];
        Long student1Id = ids[1];
        Long student2Id = ids[2];

        log.info("Task 4(b) BEFORE Student delete — courses={}, students={}, enrollments={}",
                courseRepository.findAll(), studentRepository.findAll(), enrollmentRepository.findAll());

        // Delete Student 1; Enrollment for Student 1 is removed, but shared Course must survive
        transactionTemplate.executeWithoutResult(status -> {
            Student s1 = studentRepository.findById(student1Id).orElseThrow();
            studentRepository.delete(s1);
        });

        log.info("Task 4(b) AFTER Student delete — courses={}, students={}, enrollments={}",
                courseRepository.findAll(), studentRepository.findAll(), enrollmentRepository.findAll());

        assertTrue(courseRepository.findById(courseId).isPresent(), "Shared Course must NOT be deleted");
        assertFalse(studentRepository.findById(student1Id).isPresent(), "Deleted Student must be gone");
        assertTrue(studentRepository.findById(student2Id).isPresent(), "Other Student must remain");
        assertEquals(1, enrollmentRepository.findByCourseId(courseId).size(), "Other Student enrollment survives");

        // Cleanup
        transactionTemplate.executeWithoutResult(status -> {
            studentRepository.deleteById(student2Id);
            courseRepository.deleteById(courseId);
        });
    }
}
