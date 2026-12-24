package com.pm.patientservice.mapper;

import com.pm.patientservice.dto.PatientRequestDTO;
import com.pm.patientservice.dto.PatientResponseDTO;
import com.pm.patientservice.model.Patient;
import java.time.LocalDate;

public class PatientMapper {
    public static PatientResponseDTO toDTO(Patient patient) {
        PatientResponseDTO dto = new PatientResponseDTO();
        dto.setId(patient.getId().toString());
        dto.setFirstName(patient.getFirstName());
        dto.setLastName(patient.getLastName());
        dto.setGender(patient.getGender());
        dto.setPatientCategory(patient.getPatientCategory());
        dto.setAddress(patient.getAddress());
        dto.setEmail(patient.getEmail());
        dto.setPhone(patient.getPhone());
        dto.setDateOfBirth(patient.getDateOfBirth().toString());
        dto.setRegisteredDate(patient.getRegisteredDate() == null ? null : patient.getRegisteredDate().toString());
        dto.setBloodGroup(patient.getBloodGroup());
        dto.setEmergencyContactName(patient.getEmergencyContactName());
        dto.setEmergencyContactPhone(patient.getEmergencyContactPhone());
        dto.setEmergencyContactRelation(patient.getEmergencyContactRelation());
        dto.setMedicalHistory(patient.getMedicalHistory());
        dto.setAllergies(patient.getAllergies());
        dto.setCurrentMedications(patient.getCurrentMedications());
        return dto;
    }

    public static Patient toModel(PatientRequestDTO request) {
        Patient patient = new Patient();
        patient.setFirstName(request.getFirstName().trim());
        patient.setLastName(request.getLastName().trim());
        patient.setGender(request.getGender());
        patient.setPatientCategory(request.getPatientCategory() == null || request.getPatientCategory().isBlank() ? "GENERAL" : request.getPatientCategory());
        patient.setAddress(request.getAddress());
        patient.setEmail(request.getEmail());
        patient.setPhone(request.getPhone());
        patient.setDateOfBirth(LocalDate.parse(request.getDateOfBirth()));
        if (request.getRegisteredDate() != null && !request.getRegisteredDate().isBlank()) {
            patient.setRegisteredDate(LocalDate.parse(request.getRegisteredDate()));
        }
        patient.setBloodGroup(request.getBloodGroup());
        patient.setEmergencyContactName(request.getEmergencyContactName());
        patient.setEmergencyContactPhone(request.getEmergencyContactPhone());
        patient.setEmergencyContactRelation(request.getEmergencyContactRelation());
        patient.setMedicalHistory(request.getMedicalHistory());
        patient.setAllergies(request.getAllergies());
        patient.setCurrentMedications(request.getCurrentMedications());
        return patient;
    }

    public static void updatePatient(Patient patient, PatientRequestDTO request) {
    patient.setFirstName(request.getFirstName().trim());
    patient.setLastName(request.getLastName().trim());
    patient.setGender(request.getGender());
    patient.setPatientCategory(
            request.getPatientCategory() == null || request.getPatientCategory().isBlank()
                    ? "GENERAL"
                    : request.getPatientCategory()
    );
    patient.setAddress(request.getAddress());
    patient.setEmail(request.getEmail());
    patient.setPhone(request.getPhone());
    patient.setDateOfBirth(LocalDate.parse(request.getDateOfBirth()));
    patient.setBloodGroup(request.getBloodGroup());
    patient.setEmergencyContactName(request.getEmergencyContactName());
    patient.setEmergencyContactPhone(request.getEmergencyContactPhone());
    patient.setEmergencyContactRelation(request.getEmergencyContactRelation());
    patient.setMedicalHistory(request.getMedicalHistory());
    patient.setAllergies(request.getAllergies());
    patient.setCurrentMedications(request.getCurrentMedications());
}
}
