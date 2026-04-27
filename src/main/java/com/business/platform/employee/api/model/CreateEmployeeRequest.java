package com.business.platform.employee.api.model;

import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
public class CreateEmployeeRequest {
    private String firstName;
    private String lastName;
    private String emailAddress;
}