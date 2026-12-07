package com.pm.patientservice.dto;

import com.pm.patientservice.dto.validators.CreatePatientValidationGroup;
import com.pm.patientservice.model.EmergencyContact;
import jakarta.validation.Valid;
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

    @NotBlank @Email
    private String email;
    @NotBlank
    private String phone;
    @NotBlank
    private String address;
    @NotBlank
    private String dateOfBirth;
    @NotBlank(groups = CreatePatientValidationGroup.class)
    private String registeredDate;

    private String bloodGroup;
    @Valid
    private EmergencyContact emergencyContact;
    private String medicalHistory;
    private String allergies;
    private String currentMedications;
}