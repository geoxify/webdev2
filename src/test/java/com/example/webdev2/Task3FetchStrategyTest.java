package com.example.webdev2;

import com.example.webdev2.model.Department;
import com.example.webdev2.model.Employee;
import com.example.webdev2.repository.DepartmentRepository;
import com.example.webdev2.service.EmployeeFetchService;
import jakarta.persistence.EntityManagerFactory;
import org.hibernate.LazyInitializationException;
import org.hibernate.SessionFactory;
import org.hibernate.stat.Statistics;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;

import java.io.PrintWriter;
import java.io.StringWriter;

import static org.junit.jupiter.api.Assertions.*;

@SpringBootTest(properties = "spring.jpa.properties.hibernate.generate_statistics=true")
@DisplayName("Task 3 — Fetch Strategies Experiment (LAZY vs @Transactional vs JOIN FETCH)")
class Task3FetchStrategyTest {

    private static final Logger log = LoggerFactory.getLogger(Task3FetchStrategyTest.class);

    @Autowired
    private DepartmentRepository departmentRepository;

    @Autowired
    private EmployeeFetchService employeeFetchService;

    @Autowired
    private EntityManagerFactory entityManagerFactory;

    private Long savedDeptId;
    private Long savedEmpId;

    @BeforeEach
    void seedDepartmentAndEmployee() {
        Department dept = new Department("Surgery Unit", "Wing B");
        Employee emp = new Employee("Dr. Carla Diaz", "Lead Surgeon", "carla.t3@vetclinic.local");
        dept.addEmployee(emp);
        Department saved = departmentRepository.save(dept);
        savedDeptId = saved.getId();
        savedEmpId = saved.getEmployees().get(0).getId();
    }

    @AfterEach
    void cleanup() {
        if (savedDeptId != null) {
            departmentRepository.deleteById(savedDeptId);
        }
    }

    @Test
    @DisplayName("Reproduces LazyInitializationException and compares @Transactional vs JOIN FETCH query counts")
    void testLazyFailureAndBothFixes() {
        Statistics stats = entityManagerFactory.unwrap(SessionFactory.class).getStatistics();
        stats.setStatisticsEnabled(true);

        // 1. Reproduce LazyInitializationException outside transaction
        stats.clear();
        log.info("=== VARIANT 1: Non-transactional LAZY read ===");
        LazyInitializationException lazyEx = assertThrows(LazyInitializationException.class,
                () -> employeeFetchService.getDepartmentNameOutsideTransaction(savedEmpId));
        long lazyQueries = stats.getPrepareStatementCount();
        StringWriter sw = new StringWriter();
        lazyEx.printStackTrace(new PrintWriter(sw));
        log.info("VARIANT 1 SQL count = {}, exception stack trace:\n{}", lazyQueries, sw);

        // 2. Fix (a): @Transactional
        stats.clear();
        log.info("=== VARIANT 2: @Transactional(readOnly = true) ===");
        String deptViaTx = employeeFetchService.getDepartmentNameTransactional(savedEmpId);
        long txQueries = stats.getPrepareStatementCount();
        assertEquals("Surgery Unit", deptViaTx);
        log.info("VARIANT 2 result='{}', SQL count = {}", deptViaTx, txQueries);

        // 3. Fix (b): JOIN FETCH repository query
        stats.clear();
        log.info("=== VARIANT 3: JOIN FETCH query ===");
        String deptViaFetchJoin = employeeFetchService.getDepartmentNameWithFetchJoin(savedEmpId);
        long fetchJoinQueries = stats.getPrepareStatementCount();
        assertEquals("Surgery Unit", deptViaFetchJoin);
        log.info("VARIANT 3 result='{}', SQL count = {}", deptViaFetchJoin, fetchJoinQueries);

        assertEquals(1L, lazyQueries);
        assertEquals(2L, txQueries);
        assertEquals(1L, fetchJoinQueries);
    }
}
