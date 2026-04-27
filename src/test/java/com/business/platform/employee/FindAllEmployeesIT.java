package com.business.platform.employee;

import com.business.platform.employee.api.behavior.FindAllEmployees;
import com.business.platform.employee.api.model.EmployeeDetails;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

@SpringBootTest
@Transactional
class FindAllEmployeesIT {

    @Autowired
    private FindAllEmployees findAllEmployees;

    @Test
    void findsAllSeededEmployees() {
        List<EmployeeDetails> employees = findAllEmployees.findAllEmployees();

        assertThat(employees).isNotEmpty();
        assertThat(employees)
                .extracting(EmployeeDetails::getFirstName)
                .contains("Dennis", "Jeremy", "Lynn");
    }

    @Test
    void returnsEmployeeDetailsWithAllFieldsPopulated() {
        List<EmployeeDetails> employees = findAllEmployees.findAllEmployees();

        EmployeeDetails dennis = employees.stream()
                .filter(e -> "Dennis".equals(e.getFirstName()))
                .findFirst()
                .orElseThrow();

        assertThat(dennis.getEmployeeId()).isNotNull();
        assertThat(dennis.getLastName()).isEqualTo("Kalaygian");
        assertThat(dennis.getEmailAddress()).isEqualTo("dennis@gmail.com");
    }
}
