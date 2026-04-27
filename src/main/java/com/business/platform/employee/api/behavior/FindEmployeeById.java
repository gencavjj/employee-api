package com.business.platform.employee.api.behavior;

import com.business.platform.employee.api.model.EmployeeDetails;

public interface FindEmployeeById {
    EmployeeDetails findEmployeeById(int employeeId);
}
