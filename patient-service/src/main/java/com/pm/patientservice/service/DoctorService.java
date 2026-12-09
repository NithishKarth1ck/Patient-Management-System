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
import java.util.UUID;

@Service
@Transactional(readOnly = true)
public class DoctorService {
    private final DoctorRepository doctorRepository;
    public DoctorService(DoctorRepository doctorRepository) { this.doctorRepository = doctorRepository; }

    public List<DoctorResponseDTO> getDoctors() { return doctorRepository.findAll().stream().map(this::toResponse).toList(); }

    @Transactional
    public DoctorResponseDTO createDoctor(DoctorRequestDTO request) {
        String email = normalizeEmail(request.getEmail());
        if (email != null && doctorRepository.existsByEmailIgnoreCase(email))
            throw new ResponseStatusException(HttpStatus.CONFLICT, "A doctor with this email already exists.");
        Doctor doctor = new Doctor();
        apply(doctor, request, email);
        doctor.setActive(true);
        return toResponse(doctorRepository.save(doctor));
    }

    @Transactional
    public DoctorResponseDTO updateDoctor(UUID id, DoctorRequestDTO request) {
        Doctor doctor = doctorRepository.findById(id).orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Doctor not found."));
        String email = normalizeEmail(request.getEmail());
        if (email != null && doctorRepository.existsByEmailIgnoreCase(email) && !email.equalsIgnoreCase(doctor.getEmail()))
            throw new ResponseStatusException(HttpStatus.CONFLICT, "A doctor with this email already exists.");
        apply(doctor, request, email);
        return toResponse(doctorRepository.save(doctor));
    }

    @Transactional
    public void deactivateDoctor(UUID id) {
        Doctor doctor = doctorRepository.findById(id).orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Doctor not found."));
        doctor.setActive(false);
        doctorRepository.save(doctor);
    }

    private String normalizeEmail(String email) { return email == null || email.isBlank() ? null : email.trim().toLowerCase(); }
    private void apply(Doctor doctor, DoctorRequestDTO r, String email) {
        doctor.setFirstName(r.getFirstName().trim()); doctor.setLastName(r.getLastName().trim());
        doctor.setQualification(r.getQualification().trim()); doctor.setSpecialization(r.getSpecialization().trim());
        doctor.setEmail(email); doctor.setPhone(r.getPhone().trim()); doctor.setYearsOfExperience(r.getYearsOfExperience());
        doctor.setConsultationFee(r.getConsultationFee()); doctor.setLanguages(r.getLanguages() == null ? List.of() : r.getLanguages());
    }
    private DoctorResponseDTO toResponse(Doctor d) {
        DoctorResponseDTO r = new DoctorResponseDTO(); r.setId(d.getId().toString()); r.setFirstName(d.getFirstName());
        r.setLastName(d.getLastName()); r.setQualification(d.getQualification()); r.setSpecialization(d.getSpecialization());
        r.setEmail(d.getEmail()); r.setPhone(d.getPhone()); r.setYearsOfExperience(d.getYearsOfExperience());
        r.setConsultationFee(d.getConsultationFee()); r.setLanguages(d.getLanguages() == null ? List.of() : List.copyOf(d.getLanguages()));
        r.setActive(d.isActive()); return r;
    }
}
