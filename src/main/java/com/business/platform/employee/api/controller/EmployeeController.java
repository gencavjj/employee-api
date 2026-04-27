package com.business.platform.employee.api.controller;

import com.business.platform.employee.api.behavior.*;
import com.business.platform.employee.api.model.CreateEmployeeRequest;
import com.business.platform.employee.api.model.EmployeeDetails;
import com.business.platform.employee.api.model.UpdateEmployeeRequest;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.CrossOrigin;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@CrossOrigin(origins = "http://localhost:4200")
@RestController
@RequestMapping("/api/employees")
@RequiredArgsConstructor
public class EmployeeController {

    private final FindAllEmployees findAllEmployees;
    private final FindEmployeeById findEmployeeById;
    private final CreateEmployee createEmployee;
    private final UpdateEmployee updateEmployee;
    private final DeleteEmployee deleteEmployee;

    @GetMapping
    public ResponseEntity<List<EmployeeDetails>> findAll() {
        return ResponseEntity.ok(findAllEmployees.findAllEmployees());
    }

    @GetMapping("/{employeeId}")
    public ResponseEntity<EmployeeDetails> findById(@PathVariable int employeeId) {
        return ResponseEntity.ok(findEmployeeById.findEmployeeById(employeeId));
    }

    @PostMapping
    public ResponseEntity<EmployeeDetails> create(@RequestBody CreateEmployeeRequest request) {
        EmployeeDetails created = createEmployee.createEmployee(request);
        return ResponseEntity.status(HttpStatus.CREATED).body(created);
    }

    @PutMapping("/{employeeId}")
    public ResponseEntity<EmployeeDetails> update(@PathVariable int employeeId,
                                                  @RequestBody UpdateEmployeeRequest request) {
        return ResponseEntity.ok(updateEmployee.updateEmployee(employeeId, request));
    }

    @DeleteMapping("/{employeeId}")
    public ResponseEntity<Void> delete(@PathVariable int employeeId) {
        deleteEmployee.deleteEmployee(employeeId);
        return ResponseEntity.noContent().build();
    }
}