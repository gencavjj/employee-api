package com.business.platform.employee;

import com.business.platform.employee.api.behavior.CreateEmployee;
import com.business.platform.employee.api.model.CreateEmployeeRequest;
import com.business.platform.employee.api.model.EmployeeDetails;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.transaction.annotation.Transactional;

import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

@SpringBootTest
@Transactional
class CreateEmployeeIT {

    @Autowired
    private CreateEmployee createEmployee;

    @Test
    void createsEmployee() {
        String uniqueSuffix = UUID.randomUUID().toString().substring(0, 8);
        CreateEmployeeRequest request = new CreateEmployeeRequest();
        request.setFirstName("Test");
        request.setLastName("User-" + uniqueSuffix);
        request.setEmailAddress("test-" + uniqueSuffix + "@example.com");

        EmployeeDetails created = createEmployee.createEmployee(request);

        assertThat(created.getEmployeeId()).isNotNull();
        assertThat(created.getEmployeeId()).isGreaterThan(0);
        assertThat(created.getFirstName()).isEqualTo("Test");
        assertThat(created.getLastName()).isEqualTo("User-" + uniqueSuffix);
        assertThat(created.getEmailAddress()).isEqualTo("test-" + uniqueSuffix + "@example.com");
    }
}
