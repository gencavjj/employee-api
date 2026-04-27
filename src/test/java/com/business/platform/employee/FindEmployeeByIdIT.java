package com.business.platform.employee;

import com.business.platform.employee.api.behavior.FindEmployeeById;
import com.business.platform.employee.api.model.EmployeeDetails;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@SpringBootTest
@Transactional
class FindEmployeeByIdIT {

    @Autowired
    private FindEmployeeById findEmployeeById;

    @Test
    void findsEmployeeById() {
        EmployeeDetails dennis = findEmployeeById.findEmployeeById(1);

        assertThat(dennis.getEmployeeId()).isEqualTo(1);
        assertThat(dennis.getFirstName()).isEqualTo("Dennis");
        assertThat(dennis.getLastName()).isEqualTo("Kalaygian");
        assertThat(dennis.getEmailAddress()).isEqualTo("dennis@gmail.com");
    }

    @Test
    void throws404WhenEmployeeDoesNotExist() {
        assertThatThrownBy(() -> findEmployeeById.findEmployeeById(99999))
                .isInstanceOf(ResponseStatusException.class)
                .hasMessageContaining("99999")
                .hasMessageContaining("not found");
    }
}
