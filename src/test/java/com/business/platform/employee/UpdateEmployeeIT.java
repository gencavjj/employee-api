package com.business.platform.employee;

import com.business.platform.employee.api.behavior.UpdateEmployee;
import com.business.platform.employee.api.model.EmployeeDetails;
import com.business.platform.employee.api.model.UpdateEmployeeRequest;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@SpringBootTest
@Transactional
class UpdateEmployeeIT {

    @Autowired
    private UpdateEmployee updateEmployee;

    @Test
    void updatesEmployee() {
        UpdateEmployeeRequest request = new UpdateEmployeeRequest();
        request.setFirstName("Jeremiah");
        request.setLastName("Gencavage-Updated");
        request.setEmailAddress("jeremy.updated@example.com");

        EmployeeDetails updated = updateEmployee.updateEmployee(2, request);

        assertThat(updated.getEmployeeId()).isEqualTo(2);
        assertThat(updated.getFirstName()).isEqualTo("Jeremiah");
        assertThat(updated.getLastName()).isEqualTo("Gencavage-Updated");
        assertThat(updated.getEmailAddress()).isEqualTo("jeremy.updated@example.com");
    }

    @Test
    void throws404WhenEmployeeDoesNotExist() {
        UpdateEmployeeRequest request = new UpdateEmployeeRequest();
        request.setFirstName("Ghost");
        request.setLastName("Employee");
        request.setEmailAddress("ghost@example.com");

        assertThatThrownBy(() -> updateEmployee.updateEmployee(99999, request))
                .isInstanceOf(ResponseStatusException.class)
                .hasMessageContaining("99999")
                .hasMessageContaining("not found");
    }
}
