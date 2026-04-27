package com.business.platform.employee.internal;

import com.business.platform.employee.api.behavior.*;
import com.business.platform.employee.api.model.CreateEmployeeRequest;
import com.business.platform.employee.api.model.EmployeeDetails;
import com.business.platform.employee.api.model.UpdateEmployeeRequest;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.util.List;

@Service
@RequiredArgsConstructor
class EmployeeService implements
        FindAllEmployees,
        FindEmployeeById,
        CreateEmployee,
        UpdateEmployee,
        DeleteEmployee {

    private final EmployeeRepository employeeRepository;

    @Override
    public List<EmployeeDetails> findAllEmployees() {
        return employeeRepository.findAll()
                .stream()
                .map(this::toDetails)
                .toList();
    }

    @Override
    public EmployeeDetails findEmployeeById(int employeeId) {
        return employeeRepository.findById(employeeId)
                .map(this::toDetails)
                .orElseThrow(() -> notFound(employeeId));
    }

    @Override
    @Transactional
    public EmployeeDetails createEmployee(CreateEmployeeRequest request) {
        Employee employee = new Employee();
        employee.setFirstName(request.getFirstName());
        employee.setLastName(request.getLastName());
        employee.setEmailAddress(request.getEmailAddress());
        return toDetails(employeeRepository.save(employee));
    }

    @Override
    @Transactional
    public EmployeeDetails updateEmployee(int employeeId, UpdateEmployeeRequest request) {
        Employee employee = employeeRepository.findById(employeeId)
                .orElseThrow(() -> notFound(employeeId));
        employee.setFirstName(request.getFirstName());
        employee.setLastName(request.getLastName());
        employee.setEmailAddress(request.getEmailAddress());
        return toDetails(employeeRepository.save(employee));
    }

    @Override
    @Transactional
    public void deleteEmployee(int employeeId) {
        if (!employeeRepository.existsById(employeeId)) {
            throw notFound(employeeId);
        }
        employeeRepository.deleteById(employeeId);
    }

    private EmployeeDetails toDetails(Employee employee) {
        EmployeeDetails details = new EmployeeDetails();
        details.setEmployeeId(employee.getEmployeeId());
        details.setFirstName(employee.getFirstName());
        details.setLastName(employee.getLastName());
        details.setEmailAddress(employee.getEmailAddress());
        return details;
    }

    private static ResponseStatusException notFound(int employeeId) {
        return new ResponseStatusException(HttpStatus.NOT_FOUND,
                "Employee " + employeeId + " not found");
    }
}