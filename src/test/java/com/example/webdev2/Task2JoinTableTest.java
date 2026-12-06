package com.example.webdev2;

import com.example.webdev2.model.Course;
import com.example.webdev2.model.Student;
import com.example.webdev2.repository.CourseRepository;
import com.example.webdev2.repository.StudentRepository;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.transaction.annotation.Transactional;

import static org.junit.jupiter.api.Assertions.*;

@SpringBootTest
@Transactional
@DisplayName("Task 2 Part 1 — Basic @ManyToMany @JoinTable")
class Task2JoinTableTest {

    @Autowired
    private StudentRepository studentRepository;

    @Autowired
    private CourseRepository courseRepository;

    @Test
    @DisplayName("Basic @ManyToMany persists link rows into student_course join table")
    void testManyToManyJoinTable() {
        Course webdev = courseRepository.save(new Course("WEBDEV2", "Java Spring Boot"));
        Course infoman = courseRepository.save(new Course("INFOMAN1", "Database Systems"));

        Student student = new Student("2511028", "Geoff Cariño");
        student.enrollCourse(webdev);
        student.enrollCourse(infoman);

        Student saved = studentRepository.saveAndFlush(student);
        assertEquals(2, saved.getCourses().size());
    }
}
