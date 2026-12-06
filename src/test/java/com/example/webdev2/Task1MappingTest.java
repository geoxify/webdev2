package com.example.webdev2;

import com.example.webdev2.model.Department;
import com.example.webdev2.model.Employee;
import com.example.webdev2.model.User;
import com.example.webdev2.model.UserProfile;
import com.example.webdev2.repository.DepartmentRepository;
import com.example.webdev2.repository.EmployeeRepository;
import com.example.webdev2.repository.UserRepository;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

@SpringBootTest
@Transactional
@DisplayName("Task 1 — 1:1 User/UserProfile and 1:N Department/Employee Mappings")
class Task1MappingTest {

    private static final Logger log = LoggerFactory.getLogger(Task1MappingTest.class);

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private DepartmentRepository departmentRepository;

    @Autowired
    private EmployeeRepository employeeRepository;

    @Test
    @DisplayName("Bidirectional 1:1 User-UserProfile persists profile_id FK and resolves inverse side")
    void testOneToOneUserAndProfile() {
        User user = new User("geoxify_t1", "geoff@example.com", LocalDateTime.now());
        UserProfile profile = new UserProfile("Geoff Cariño", "Backend engineering student", "09171234567");
        user.assignProfile(profile);

        User saved = userRepository.saveAndFlush(user);
        assertNotNull(saved.getId());
        assertNotNull(saved.getProfile().getId());
        assertSame(saved, saved.getProfile().getUser());
        log.info("Task 1 1:1 saved user={}, profile={}", saved, saved.getProfile());
    }

    @Test
    @DisplayName("Bidirectional 1:N Department-Employee cascades save and findAll returns linked data")
    void testOneToManyDepartmentAndEmployees() {
        Department engineering = new Department("Clinic Operations", "Building A");
        Employee e1 = new Employee("Alice Santos", "Receptionist", "alice@vetclinic.local");
        Employee e2 = new Employee("Marco Reyes", "Vet Tech", "marco@vetclinic.local");

        engineering.addEmployee(e1);
        engineering.addEmployee(e2);

        Department savedDept = departmentRepository.saveAndFlush(engineering);
        assertNotNull(savedDept.getId());
        assertNotNull(e1.getId());
        assertNotNull(e2.getId());

        List<Department> allDepartments = departmentRepository.findAll();
        List<Employee> allEmployees = employeeRepository.findAll();

        assertTrue(allDepartments.stream().anyMatch(d -> "Clinic Operations".equals(d.getName()) && d.getEmployees().size() == 2));
        assertTrue(allEmployees.stream().allMatch(emp -> emp.getDepartment() != null));
        log.info("Task 1 1:N findAll departments={}, employees={}", allDepartments, allEmployees);
    }
}
