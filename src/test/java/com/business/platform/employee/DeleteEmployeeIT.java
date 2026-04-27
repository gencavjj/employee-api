package com.business.platform.employee;

import com.business.platform.employee.api.behavior.DeleteEmployee;
import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceContext;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@SpringBootTest
@Transactional
class DeleteEmployeeIT {

    @Autowired
    private DeleteEmployee deleteEmployee;

    @Autowired
    private JdbcTemplate jdbcTemplate;

    @PersistenceContext
    private EntityManager entityManager;

    @Test
    void deletesEmployeeById() {
        int idToDelete = 3;        // Lynn, from schema-h2.sql

        assertThat(employeeExists(idToDelete)).isTrue();

        deleteEmployee.deleteEmployee(idToDelete);
        entityManager.flush();     // force the pending DELETE to actually hit the DB
                                   // before JdbcTemplate verifies (Hibernate normally defers
                                   // until commit, which never happens under @Transactional rollback)

        assertThat(employeeExists(idToDelete)).isFalse();
    }

    @Test
    void throws404WhenEmployeeDoesNotExist() {
        assertThatThrownBy(() -> deleteEmployee.deleteEmployee(99999))
                .isInstanceOf(ResponseStatusException.class)
                .hasMessageContaining("99999")
                .hasMessageContaining("not found");
    }

    private boolean employeeExists(int id) {
        Integer count = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM EMPLOYEE WHERE EMPLOYEE_ID = ?",
                Integer.class,
                id
        );
        return count != null && count > 0;
    }
}
