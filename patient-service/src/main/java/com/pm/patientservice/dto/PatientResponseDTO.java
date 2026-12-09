package com.pm.patientservice.dto;

import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
public class PatientResponseDTO {
    private String id;
    private String firstName;
    private String lastName;
    private String gender;
    private String patientCategory;
    private String email;
    private String phone;
    private String address;
    private String dateOfBirth;
    private String registeredDate;
    private String bloodGroup;
    private String emergencyContactName;
    private String emergencyContactPhone;
    private String emergencyContactRelation;
    private String medicalHistory;
    private String allergies;
    private String currentMedications;
}
