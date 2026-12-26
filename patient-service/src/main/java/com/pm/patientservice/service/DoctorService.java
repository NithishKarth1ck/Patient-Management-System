
package com.pm.patientservice.service;

import com.pm.authservice.model.User;
import com.pm.authservice.service.CurrentUserService;
import com.pm.patientservice.dto.DoctorRequestDTO;
import com.pm.patientservice.dto.DoctorResponseDTO;
import com.pm.patientservice.model.Doctor;
import com.pm.patientservice.repository.DoctorRepository;

import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.util.List;
import java.util.UUID;

@Service
@Transactional(readOnly = true)
public class DoctorService {

    private final DoctorRepository doctorRepository;
    private final CurrentUserService currentUserService;

    public DoctorService(
            DoctorRepository doctorRepository,
            CurrentUserService currentUserService) {

        this.doctorRepository = doctorRepository;
        this.currentUserService = currentUserService;
    }

    public List<DoctorResponseDTO> getDoctors() {

        User user = currentUserService.getCurrentUser();

        return doctorRepository.findAllByUser(user)
                .stream()
                .map(this::toResponse)
                .toList();
    }

    @Transactional
    public DoctorResponseDTO createDoctor(DoctorRequestDTO request) {

        User user = currentUserService.getCurrentUser();
        String email = normalizeEmail(request.getEmail());

        if (email != null &&
                doctorRepository.existsByEmailIgnoreCaseAndUser(email, user)) {
            throw new ResponseStatusException(
                    HttpStatus.CONFLICT,
                    "A doctor with this email already exists.");
        }

        Doctor doctor = new Doctor();

        doctor.setUser(user);
        apply(doctor, request, email);
        doctor.setActive(true);

        return toResponse(doctorRepository.save(doctor));
    }

    @Transactional
    public DoctorResponseDTO updateDoctor(
            UUID id,
            DoctorRequestDTO request) {

        User user = currentUserService.getCurrentUser();

        Doctor doctor = doctorRepository.findByIdAndUser(id, user)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND,
                        "Doctor not found."));

        String email = normalizeEmail(request.getEmail());

        if (email != null &&
                doctorRepository.existsByEmailIgnoreCaseAndIdNotAndUser(
                        email, id, user)) {
            throw new ResponseStatusException(
                    HttpStatus.CONFLICT,
                    "A doctor with this email already exists.");
        }

        apply(doctor, request, email);

        return toResponse(doctorRepository.save(doctor));
    }

    @Transactional
    public void deactivateDoctor(UUID id) {

        User user = currentUserService.getCurrentUser();

        Doctor doctor = doctorRepository.findByIdAndUser(id, user)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND,
                        "Doctor not found."));

        doctor.setActive(false);
        doctorRepository.save(doctor);
    }

    private String normalizeEmail(String email) {
        return email == null || email.isBlank()
                ? null
                : email.trim().toLowerCase();
    }

    private void apply(
            Doctor doctor,
            DoctorRequestDTO request,
            String email) {

        doctor.setFirstName(request.getFirstName().trim());
        doctor.setLastName(request.getLastName().trim());
        doctor.setQualification(request.getQualification().trim());
        doctor.setSpecialization(request.getSpecialization().trim());
        doctor.setEmail(email);
        doctor.setPhone(request.getPhone().trim());
        doctor.setYearsOfExperience(request.getYearsOfExperience());
        doctor.setConsultationFee(request.getConsultationFee());

        doctor.setLanguages(
                request.getLanguages() == null
                        ? List.of()
                        : request.getLanguages());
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

        response.setLanguages(
                doctor.getLanguages() == null
                        ? List.of()
                        : List.copyOf(doctor.getLanguages()));

        response.setActive(doctor.isActive());

        return response;
    }
}
