package com.pm.patientservice.service;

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
@Transactional(readOnly=true)
public class AppointmentService {
    private final AppointmentRepository appointmentRepository;
    private final PatientRepository patientRepository;
    private final DoctorRepository doctorRepository;
    public AppointmentService(AppointmentRepository appointments, PatientRepository patients, DoctorRepository doctors) {
        this.appointmentRepository=appointments; 
        this.patientRepository=patients; 
        this.doctorRepository=doctors;
    }
    public List<AppointmentResponseDTO> getAppointments() {
        return appointmentRepository.findAllByOrderByStartAtDesc().stream().map(this::toResponse).toList();
    }

    public void validateAvailability(AppointmentRequestDTO request) {
        validateRange(request);
        Patient patient = patientRepository.findById(request.getPatientId())
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Patient not found."));
        Doctor doctor = doctorRepository.findById(request.getDoctorId())
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Doctor not found."));
        ensureDoctorActive(doctor);
        ensureNoOverlap(patient.getId(), doctor.getId(), request, null);
    }

    @Transactional 
    public AppointmentResponseDTO createAppointment(AppointmentRequestDTO request) {
        return createAppointment(request, null);
    }

    @Transactional 
    public AppointmentResponseDTO createPaidAppointment(AppointmentRequestDTO request, String paymentId) {
        return appointmentRepository.findByPaymentId(paymentId)
                .map(this::toResponse)
                .orElseGet(() -> createAppointment(request, paymentId));
    }

    private AppointmentResponseDTO createAppointment(AppointmentRequestDTO request, String paymentId) {
        validateRange(request);
        Patient patient=patientRepository.findById(request.getPatientId()).orElseThrow(()->new ResponseStatusException(HttpStatus.NOT_FOUND,"Patient not found."));
        Doctor doctor=doctorRepository.findById(request.getDoctorId()).orElseThrow(()->new ResponseStatusException(HttpStatus.NOT_FOUND,"Doctor not found."));
        ensureDoctorActive(doctor);
        ensureNoOverlap(patient.getId(),doctor.getId(),request,null);
        Appointment a=new Appointment(); 
        a.setPatient(patient); 
        a.setDoctor(doctor); 
        apply(a,request);
        a.setStatus(AppointmentStatus.BOOKED);
        a.setPaymentId(paymentId);
        return toResponse(appointmentRepository.save(a));
    }

    @Transactional 
    public AppointmentResponseDTO updateAppointment(UUID id, AppointmentRequestDTO request) {
        validateRange(request);
        Appointment a=appointmentRepository.findById(id).orElseThrow(()->new ResponseStatusException(HttpStatus.NOT_FOUND,"Appointment not found."));
        if(a.getStatus()==AppointmentStatus.CANCELLED || a.getStatus()==AppointmentStatus.COMPLETED)
            throw new ResponseStatusException(HttpStatus.CONFLICT,"Cancelled or completed appointments cannot be edited.");
        Patient patient=patientRepository.findById(request.getPatientId()).orElseThrow(()->new ResponseStatusException(HttpStatus.NOT_FOUND,"Patient not found."));
        Doctor doctor=doctorRepository.findById(request.getDoctorId()).orElseThrow(()->new ResponseStatusException(HttpStatus.NOT_FOUND,"Doctor not found."));
        ensureDoctorActive(doctor); 
        ensureNoOverlap(patient.getId(),doctor.getId(),request,id);
        a.setPatient(patient); 
        a.setDoctor(doctor); 
        apply(a,request);
        return toResponse(appointmentRepository.save(a));
    }

    @Transactional 
    public void cancelAppointment(UUID id) {
        Appointment a=appointmentRepository.findById(id).orElseThrow(()->new ResponseStatusException(HttpStatus.NOT_FOUND,"Appointment not found."));
        if(a.getStatus()==AppointmentStatus.COMPLETED) throw new ResponseStatusException(HttpStatus.CONFLICT,"Completed appointments cannot be cancelled.");
        a.setStatus(AppointmentStatus.CANCELLED); appointmentRepository.save(a);
    }

    private void validateRange(AppointmentRequestDTO r) {
        if(r.getStartAt()==null || r.getEndAt()==null || !r.getStartAt().isBefore(r.getEndAt()))
        throw new ResponseStatusException(HttpStatus.BAD_REQUEST,"Appointment end time must be after its start time.");
    }

    private void ensureDoctorActive(Doctor d) { 
        if(!d.isActive()) throw new ResponseStatusException(HttpStatus.CONFLICT,"This doctor is not accepting appointments."); 
    }
    private void ensureNoOverlap(UUID patientId,UUID doctorId,AppointmentRequestDTO r,UUID exclude) {
        long dc=exclude==null?appointmentRepository.countDoctorOverlaps(doctorId,r.getStartAt(),r.getEndAt()):appointmentRepository.countDoctorOverlapsExcluding(doctorId,r.getStartAt(),r.getEndAt(),exclude);
        long pc=exclude==null?appointmentRepository.countPatientOverlaps(patientId,r.getStartAt(),r.getEndAt()):appointmentRepository.countPatientOverlapsExcluding(patientId,r.getStartAt(),r.getEndAt(),exclude);
        if(dc>0) throw new ResponseStatusException(HttpStatus.CONFLICT,"The selected doctor already has an appointment during this time.");
        if(pc>0) throw new ResponseStatusException(HttpStatus.CONFLICT,"The selected patient already has an appointment during this time.");
    }
    private void apply(Appointment a,AppointmentRequestDTO r) {
        a.setStartAt(r.getStartAt()); 
        a.setEndAt(r.getEndAt()); 
        a.setReasonForVisit(r.getReasonForVisit()==null?null:r.getReasonForVisit().trim());
        a.setAppointmentType(r.getAppointmentType()==null?AppointmentType.IN_PERSON:r.getAppointmentType());
    }
    private AppointmentResponseDTO toResponse(Appointment a) {
        AppointmentResponseDTO r=new AppointmentResponseDTO(); r.setId(a.getId().toString());
        r.setPatientId(a.getPatient().getId().toString());
        r.setPatientName(a.getPatient().getFirstName()+" "+a.getPatient().getLastName());
        r.setDoctorId(a.getDoctor().getId().toString()); 
        r.setDoctorName(a.getDoctor().getFirstName()+" "+a.getDoctor().getLastName());
        r.setDoctorSpecialization(a.getDoctor().getSpecialization()); 
        r.setStartAt(a.getStartAt()); 
        r.setEndAt(a.getEndAt());
        r.setStatus(a.getStatus()); 
        r.setReasonForVisit(a.getReasonForVisit()); 
        r.setAppointmentType(a.getAppointmentType()); 
        return r;
    }
}