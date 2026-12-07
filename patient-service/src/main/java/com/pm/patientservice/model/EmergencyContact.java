package com.pm.patientservice.model;

import jakarta.persistence.Embeddable;
import jakarta.validation.constraints.Size;
import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
@Embeddable
public class EmergencyContact {
    @Size(max = 120)
    private String name;

    @Size(max = 30)
    private String phone;

    @Size(max = 60)
    private String relation;
}