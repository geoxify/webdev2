package com.example.webdev2.service;

import com.example.webdev2.model.Employee;
import com.example.webdev2.repository.EmployeeRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Service comparing LAZY initialization failure vs. {@code @Transactional} and {@code JOIN FETCH}.
 */
@Service
public class EmployeeFetchService {

    private final EmployeeRepository employeeRepository;

    public EmployeeFetchService(EmployeeRepository employeeRepository) {
        this.employeeRepository = employeeRepository;
    }

    /**
     * Intentionally non-transactional: the repository transaction closes after {@code findById},
     * leaving {@code employee.getDepartment()} as an uninitialized LAZY proxy.
     */
    public String getDepartmentNameOutsideTransaction(Long employeeId) {
        Employee employee = employeeRepository.findById(employeeId)
                .orElseThrow(() -> new IllegalArgumentException("Employee not found: " + employeeId));
        return employee.getDepartment().getName();
    }

    /**
     * Fix (a): wraps the read in {@code @Transactional(readOnly = true)} so the Hibernate session
     * remains open when {@code getDepartment().getName()} triggers a second SELECT.
     */
    @Transactional(readOnly = true)
    public String getDepartmentNameTransactional(Long employeeId) {
        Employee employee = employeeRepository.findById(employeeId)
                .orElseThrow(() -> new IllegalArgumentException("Employee not found: " + employeeId));
        return employee.getDepartment().getName();
    }

    /**
     * Fix (b): loads Employee and Department together in a single SQL JOIN FETCH query.
     */
    public String getDepartmentNameWithFetchJoin(Long employeeId) {
        Employee employee = employeeRepository.findByIdWithDepartmentFetchJoin(employeeId)
                .orElseThrow(() -> new IllegalArgumentException("Employee not found: " + employeeId));
        return employee.getDepartment().getName();
    }
}
