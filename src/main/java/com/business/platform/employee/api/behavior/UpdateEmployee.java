package com.business.platform.employee.api.behavior;

import com.business.platform.employee.api.model.EmployeeDetails;
import com.business.platform.employee.api.model.UpdateEmployeeRequest;

public interface UpdateEmployee {
    EmployeeDetails updateEmployee(int employeeId, UpdateEmployeeRequest request);
}
