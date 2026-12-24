package com.pm.patientservice.service;

import com.pm.patientservice.dto.PatientRequestDTO;
import com.pm.patientservice.dto.PatientResponseDTO;
import com.pm.patientservice.exception.EmailAlreadyExistsException;
import com.pm.patientservice.exception.PatientNotFoundException;
import com.pm.patientservice.mapper.PatientMapper;
import com.pm.patientservice.model.Patient;
import com.pm.patientservice.repository.PatientRepository;
import com.pm.authservice.model.User;
import com.pm.authservice.service.CurrentUserService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import java.util.List;
import java.util.UUID;

@Service
public class PatientService {
    private static final Logger log = LoggerFactory.getLogger(PatientService.class);
    private final PatientRepository patientRepository;
    private final EmailService emailService;
    private final SmsService smsService;
    private final CurrentUserService currentUserService;

    public PatientService(PatientRepository patientRepository, EmailService emailService, SmsService smsService, CurrentUserService currentUserService) {
        this.patientRepository = patientRepository;
        this.emailService = emailService;
        this.smsService = smsService;
        this.currentUserService = currentUserService;
    }

    public List<PatientResponseDTO> getPatients() {
    User user = currentUserService.getCurrentUser();

    return patientRepository.findAllByUser(user)
            .stream()
            .map(PatientMapper::toDTO)
            .toList();
}

    public PatientResponseDTO getPatientById(UUID id) {
    User user = currentUserService.getCurrentUser();

    Patient patient = patientRepository.findByIdAndUser(id, user)
            .orElseThrow(() ->
                    new PatientNotFoundException("Patient not found with ID: " + id));

    return PatientMapper.toDTO(patient);
}

    public PatientResponseDTO createPatient(PatientRequestDTO request) {
       User user = currentUserService.getCurrentUser();

    if (patientRepository.existsByEmailAndUser(request.getEmail(), user)) {
    throw new EmailAlreadyExistsException(
            "A patient with this email already exists " + request.getEmail());
    }
        Patient patient = PatientMapper.toModel(request);

        patient.setUser(user);

        patient = patientRepository.save(patient);

        String fullName = patient.getFirstName() + " " + patient.getLastName();
        try {
            emailService.sendPatientRegistrationEmail(fullName, patient.getEmail());
        } catch (Exception e) {
            log.warn("Registration email could not be sent for patient {}: {}", patient.getId(), e.getMessage());
        }
        try {
            smsService.sendRegistrationSms(fullName, patient.getPhone());
        } catch (Exception e) {
            log.warn("Registration SMS could not be sent for patient {}: {}", patient.getId(), e.getMessage());
        }
        return PatientMapper.toDTO(patient);
    }

    public PatientResponseDTO updatePatient(UUID id, PatientRequestDTO request) {

        User user = currentUserService.getCurrentUser();

        Patient patient = patientRepository.findByIdAndUser(id, user)
            .orElseThrow(() ->
                    new PatientNotFoundException("Patient not found with ID: " + id));

        if (patientRepository.existsByEmailAndIdNotAndUser(
            request.getEmail(), id, user)) {
        throw new EmailAlreadyExistsException(
                "A patient with this email already exists " + request.getEmail());
    }

        PatientMapper.updatePatient(patient, request);

        return PatientMapper.toDTO(patientRepository.save(patient));
    }

    public void deletePatient(UUID id) {
    User user = currentUserService.getCurrentUser();

    Patient patient = patientRepository.findByIdAndUser(id, user)
            .orElseThrow(() ->
                    new PatientNotFoundException("Patient not found with ID: " + id));

    patientRepository.delete(patient);

    log.info("Patient deleted: {}", id);
}
}
