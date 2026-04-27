package com.business.platform.employee.api.behavior;

import com.business.platform.employee.api.model.CreateEmployeeRequest;
import com.business.platform.employee.api.model.EmployeeDetails;

public interface CreateEmployee {
    EmployeeDetails createEmployee(CreateEmployeeRequest request);
}
