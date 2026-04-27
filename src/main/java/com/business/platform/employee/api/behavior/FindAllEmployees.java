package com.business.platform.employee.api.behavior;

import com.business.platform.employee.api.model.EmployeeDetails;

import java.util.List;

public interface FindAllEmployees {
    List<EmployeeDetails> findAllEmployees();
}
