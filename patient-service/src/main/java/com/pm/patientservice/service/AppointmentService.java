
package com.pm.patientservice.service;

import com.pm.authservice.model.User;
import com.pm.authservice.service.CurrentUserService;
import com.pm.patientservice.dto.AppointmentRequestDTO;
import com.pm.patientservice.dto.AppointmentResponseDTO;
import com.pm.patientservice.model.*;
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
    private final CurrentUserService currentUserService;

    public AppointmentService(
            AppointmentRepository appointmentRepository,
            PatientRepository patientRepository,
            DoctorRepository doctorRepository,
            CurrentUserService currentUserService) {

        this.appointmentRepository = appointmentRepository;
        this.patientRepository = patientRepository;
        this.doctorRepository = doctorRepository;
        this.currentUserService = currentUserService;
    }

    public List<AppointmentResponseDTO> getAppointments() {

        User user = currentUserService.getCurrentUser();

        return appointmentRepository
                .findAllByUserOrderByStartAtDesc(user)
                .stream()
                .map(this::toResponse)
                .toList();
    }

    public void validateAvailability(AppointmentRequestDTO request) {

        User user = currentUserService.getCurrentUser();

        validateRange(request);

        Patient patient = patientRepository
                .findByIdAndUser(request.getPatientId(), user)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND, "Patient not found."));

        Doctor doctor = doctorRepository
                .findByIdAndUser(request.getDoctorId(), user)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND, "Doctor not found."));

        ensureDoctorActive(doctor);

        ensureNoOverlap(patient.getId(), doctor.getId(), request, null, user);
    }

    @Transactional
    public AppointmentResponseDTO createAppointment(
        AppointmentRequestDTO request) {

    User user = currentUserService.getCurrentUser();

    return createAppointment(request, null, user);
    }

    @Transactional
    public AppointmentResponseDTO createPaidAppointment(
        AppointmentRequestDTO request,
        String paymentId,
        User user) {

    if (paymentId != null) {
        var existingAppointment =
                appointmentRepository.findByPaymentIdAndUser(paymentId, user);

        if (existingAppointment.isPresent()) {
            return toResponse(existingAppointment.get());
        }
    }

    return createAppointment(request, paymentId, user);
    }

    private AppointmentResponseDTO createAppointment(
        AppointmentRequestDTO request,
        String paymentId,
        User user) {

    validateRange(request);

    Patient patient = patientRepository
            .findByIdAndUser(request.getPatientId(), user)
            .orElseThrow(() -> new ResponseStatusException(
                    HttpStatus.NOT_FOUND, "Patient not found."));

    Doctor doctor = doctorRepository
            .findByIdAndUser(request.getDoctorId(), user)
            .orElseThrow(() -> new ResponseStatusException(
                    HttpStatus.NOT_FOUND, "Doctor not found."));

    ensureDoctorActive(doctor);

    ensureNoOverlap(patient.getId(), doctor.getId(), request, null, user);

    Appointment appointment = new Appointment();

    appointment.setUser(user);
    appointment.setPatient(patient);
    appointment.setDoctor(doctor);

    apply(appointment, request);

    appointment.setStatus(AppointmentStatus.BOOKED);
    appointment.setPaymentId(paymentId);

    return toResponse(appointmentRepository.save(appointment));
}

    @Transactional
    public AppointmentResponseDTO updateAppointment(
            UUID id,
            AppointmentRequestDTO request) {

        User user = currentUserService.getCurrentUser();

        validateRange(request);

        Appointment appointment = appointmentRepository
                .findByIdAndUser(id, user)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND, "Appointment not found."));

        if (appointment.getStatus() == AppointmentStatus.CANCELLED ||
                appointment.getStatus() == AppointmentStatus.COMPLETED) {

            throw new ResponseStatusException(
                    HttpStatus.CONFLICT,
                    "Cancelled or completed appointments cannot be edited.");
        }

        Patient patient = patientRepository
                .findByIdAndUser(request.getPatientId(), user)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND, "Patient not found."));

        Doctor doctor = doctorRepository
                .findByIdAndUser(request.getDoctorId(), user)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND, "Doctor not found."));

        ensureDoctorActive(doctor);

        ensureNoOverlap(patient.getId(), doctor.getId(), request, id, user);

        appointment.setPatient(patient);
        appointment.setDoctor(doctor);

        apply(appointment, request);

        return toResponse(appointmentRepository.save(appointment));
    }

    @Transactional
    public void cancelAppointment(UUID id) {

        User user = currentUserService.getCurrentUser();

        Appointment appointment = appointmentRepository
                .findByIdAndUser(id, user)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND, "Appointment not found."));

        if (appointment.getStatus() == AppointmentStatus.COMPLETED) {
            throw new ResponseStatusException(
                    HttpStatus.CONFLICT,
                    "Completed appointments cannot be cancelled.");
        }

        appointment.setStatus(AppointmentStatus.CANCELLED);

        appointmentRepository.save(appointment);
    }

    private void validateRange(AppointmentRequestDTO request) {

        if (request.getStartAt() == null ||
                request.getEndAt() == null ||
                !request.getStartAt().isBefore(request.getEndAt())) {

            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Appointment end time must be after its start time.");
        }
    }

    private void ensureDoctorActive(Doctor doctor) {

        if (!doctor.isActive()) {
            throw new ResponseStatusException(
                    HttpStatus.CONFLICT,
                    "This doctor is not accepting appointments.");
        }
    }

    private void ensureNoOverlap(
            UUID patientId,
            UUID doctorId,
            AppointmentRequestDTO request,
            UUID exclude,
            User user) {

        long doctorCount;
        long patientCount;

        if (exclude == null) {

            doctorCount = appointmentRepository.countDoctorOverlaps(
                    doctorId, user,
                    request.getStartAt(), request.getEndAt());

            patientCount = appointmentRepository.countPatientOverlaps(
                    patientId, user,
                    request.getStartAt(), request.getEndAt());

        } else {

            doctorCount = appointmentRepository.countDoctorOverlapsExcluding(
                    doctorId, user,
                    request.getStartAt(), request.getEndAt(), exclude);

            patientCount = appointmentRepository.countPatientOverlapsExcluding(
                    patientId, user,
                    request.getStartAt(), request.getEndAt(), exclude);
        }

        if (doctorCount > 0) {
            throw new ResponseStatusException(
                    HttpStatus.CONFLICT,
                    "The selected doctor already has an appointment during this time.");
        }

        if (patientCount > 0) {
            throw new ResponseStatusException(
                    HttpStatus.CONFLICT,
                    "The selected patient already has an appointment during this time.");
        }
    }

    private void apply(
            Appointment appointment,
            AppointmentRequestDTO request) {

        appointment.setStartAt(request.getStartAt());
        appointment.setEndAt(request.getEndAt());

        appointment.setReasonForVisit(
                request.getReasonForVisit() == null
                        ? null
                        : request.getReasonForVisit().trim());

        appointment.setAppointmentType(
                request.getAppointmentType() == null
                        ? AppointmentType.IN_PERSON
                        : request.getAppointmentType());
    }

    private AppointmentResponseDTO toResponse(Appointment appointment) {

        AppointmentResponseDTO response = new AppointmentResponseDTO();

        response.setId(appointment.getId().toString());

        response.setPatientId(appointment.getPatient().getId().toString());
        response.setPatientName(
                appointment.getPatient().getFirstName() + " " +
                appointment.getPatient().getLastName());

        response.setDoctorId(appointment.getDoctor().getId().toString());
        response.setDoctorName(
                appointment.getDoctor().getFirstName() + " " +
                appointment.getDoctor().getLastName());

        response.setDoctorSpecialization(
                appointment.getDoctor().getSpecialization());

        response.setStartAt(appointment.getStartAt());
        response.setEndAt(appointment.getEndAt());
        response.setStatus(appointment.getStatus());
        response.setReasonForVisit(appointment.getReasonForVisit());
        response.setAppointmentType(appointment.getAppointmentType());

        return response;
    }
}
