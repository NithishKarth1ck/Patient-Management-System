package com.pm.patientservice.dto;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
public class PatientRequestDTO {
    @NotBlank @Size(max = 100)
    private String firstName;
    @NotBlank @Size(max = 100)
    private String lastName;
    private String gender;
    private String patientCategory = "GENERAL";

    @NotBlank @Email
    private String email;
    @NotBlank
    private String phone;
    @NotBlank
    private String address;
    @NotBlank
    private String dateOfBirth;
    private String registeredDate;

    private String bloodGroup;
    @Size(max = 120)
    private String emergencyContactName;
    @Size(max = 30)
    private String emergencyContactPhone;
    @Size(max = 60)
    private String emergencyContactRelation;
    private String medicalHistory;
    private String allergies;
    private String currentMedications;
}
