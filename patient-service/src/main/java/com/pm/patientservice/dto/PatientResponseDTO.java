package com.pm.patientservice.dto;

import com.pm.patientservice.model.EmergencyContact;
import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
public class PatientResponseDTO {
    private String id;
    private String firstName;
    private String lastName;
    private String gender;
    private String email;
    private String phone;
    private String address;
    private String dateOfBirth;
    private String registeredDate;
    private String bloodGroup;
    private EmergencyContact emergencyContact;
    private String medicalHistory;
    private String allergies;
    private String currentMedications;
}