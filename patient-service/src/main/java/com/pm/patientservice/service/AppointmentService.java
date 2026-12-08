package com.pm.patientservice.service;

import com.pm.patientservice.dto.AppointmentRequestDTO;
import com.pm.patientservice.dto.AppointmentResponseDTO;
import com.pm.patientservice.model.Appointment;
import com.pm.patientservice.model.AppointmentStatus;
import com.pm.patientservice.model.AppointmentType;
import com.pm.patientservice.model.Doctor;
import com.pm.patientservice.model.Patient;
import com.pm.patientservice.repository.AppointmentRepository;
import com.pm.patientservice.repository.DoctorRepository;
import com.pm.patientservice.repository.PatientRepository;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.util.List;
import java.util.UUID;

@Service
@Transactional(readOnly = true)
public class AppointmentService {
    private final AppointmentRepository appointmentRepository;
    private final PatientRepository patientRepository;
    private final DoctorRepository doctorRepository;

    public AppointmentService(AppointmentRepository appointmentRepository,
                               PatientRepository patientRepository,
                               DoctorRepository doctorRepository) {
        this.appointmentRepository = appointmentRepository;
        this.patientRepository = patientRepository;
        this.doctorRepository = doctorRepository;
    }

    public List<AppointmentResponseDTO> getAppointments() {
        return appointmentRepository.findAllByOrderByStartAtDesc()
                .stream().map(this::toResponse).toList();
    }

    @Transactional
    public AppointmentResponseDTO createAppointment(AppointmentRequestDTO request) {
        if (!request.getStartAt().isBefore(request.getEndAt())) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                    "Appointment end time must be after its start time.");
        }

        UUID patientId = request.getPatientId();
        UUID doctorId = request.getDoctorId();

        Patient patient = patientRepository.findById(patientId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Patient not found."));
        Doctor doctor = doctorRepository.findById(doctorId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Doctor not found."));

        if (!doctor.isActive()) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "This doctor is not accepting appointments.");
        }

        if (appointmentRepository.countDoctorOverlaps(doctorId, request.getStartAt(), request.getEndAt()) > 0) {
            throw new ResponseStatusException(HttpStatus.CONFLICT,
                    "The selected doctor already has an appointment during this time.");
        }

        if (appointmentRepository.countPatientOverlaps(patientId, request.getStartAt(), request.getEndAt()) > 0) {
            throw new ResponseStatusException(HttpStatus.CONFLICT,
                    "The selected patient already has an appointment during this time.");
        }

        Appointment appointment = new Appointment();
        appointment.setPatient(patient);
        appointment.setDoctor(doctor);
        appointment.setStartAt(request.getStartAt());
        appointment.setEndAt(request.getEndAt());
        appointment.setReasonForVisit(request.getReasonForVisit() == null
                ? null : request.getReasonForVisit().trim());
        appointment.setAppointmentType(request.getAppointmentType() == null
                ? AppointmentType.IN_PERSON : request.getAppointmentType());
        appointment.setStatus(AppointmentStatus.BOOKED);

        return toResponse(appointmentRepository.save(appointment));
    }

    private AppointmentResponseDTO toResponse(Appointment appointment) {
        AppointmentResponseDTO response = new AppointmentResponseDTO();
        response.setId(appointment.getId().toString());
        response.setPatientId(appointment.getPatient().getId().toString());
        response.setPatientName(appointment.getPatient().getFirstName() + " "
                + appointment.getPatient().getLastName());
        response.setDoctorId(appointment.getDoctor().getId().toString());
        response.setDoctorName(appointment.getDoctor().getFirstName() + " "
                + appointment.getDoctor().getLastName());
        response.setDoctorSpecialization(appointment.getDoctor().getSpecialization());
        response.setStartAt(appointment.getStartAt());
        response.setEndAt(appointment.getEndAt());
        response.setStatus(appointment.getStatus());
        response.setReasonForVisit(appointment.getReasonForVisit());
        response.setAppointmentType(appointment.getAppointmentType());
        return response;
    }
}
