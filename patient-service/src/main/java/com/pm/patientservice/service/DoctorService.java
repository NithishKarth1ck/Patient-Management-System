package com.pm.patientservice.service;

import com.pm.patientservice.dto.DoctorRequestDTO;
import com.pm.patientservice.dto.DoctorResponseDTO;
import com.pm.patientservice.model.Doctor;
import com.pm.patientservice.repository.DoctorRepository;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.util.List;

@Service
@Transactional(readOnly = true)
public class DoctorService {
    private final DoctorRepository doctorRepository;

    public DoctorService(DoctorRepository doctorRepository) {
        this.doctorRepository = doctorRepository;
    }

    public List<DoctorResponseDTO> getDoctors() {
        return doctorRepository.findAll().stream().map(this::toResponse).toList();
    }

    @Transactional
    public DoctorResponseDTO createDoctor(DoctorRequestDTO request) {
        String email = request.getEmail() == null || request.getEmail().isBlank()
                ? null : request.getEmail().trim().toLowerCase();

        if (email != null && doctorRepository.existsByEmailIgnoreCase(email)) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "A doctor with this email already exists.");
        }

        Doctor doctor = new Doctor();
        doctor.setFirstName(request.getFirstName().trim());
        doctor.setLastName(request.getLastName().trim());
        doctor.setQualification(request.getQualification().trim());
        doctor.setSpecialization(request.getSpecialization().trim());
        doctor.setEmail(email);
        doctor.setPhone(request.getPhone().trim());
        doctor.setYearsOfExperience(request.getYearsOfExperience());
        doctor.setConsultationFee(request.getConsultationFee());
        doctor.setLanguages(request.getLanguages() == null ? List.of() : request.getLanguages());
        doctor.setActive(true);

        return toResponse(doctorRepository.save(doctor));
    }

    private DoctorResponseDTO toResponse(Doctor doctor) {
        DoctorResponseDTO response = new DoctorResponseDTO();
        response.setId(doctor.getId().toString());
        response.setFirstName(doctor.getFirstName());
        response.setLastName(doctor.getLastName());
        response.setQualification(doctor.getQualification());
        response.setSpecialization(doctor.getSpecialization());
        response.setEmail(doctor.getEmail());
        response.setPhone(doctor.getPhone());
        response.setYearsOfExperience(doctor.getYearsOfExperience());
        response.setConsultationFee(doctor.getConsultationFee());
        response.setLanguages(doctor.getLanguages() == null ? List.of() : List.copyOf(doctor.getLanguages()));
        response.setActive(doctor.isActive());
        return response;
    }
}
