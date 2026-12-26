package com.pm.patientservice.service;

import com.pm.authservice.service.CurrentUserService;
import com.pm.patientservice.dto.AppointmentRequestDTO;
import com.pm.patientservice.model.AppointmentType;
import com.pm.patientservice.model.PendingAppointmentPayment;
import com.pm.patientservice.repository.PendingAppointmentPaymentRepository;
import com.pm.authservice.model.User;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.math.BigDecimal;
import java.util.UUID;

@Service
public class PendingAppointmentPaymentCompletionService {

    private final PendingAppointmentPaymentRepository pendingPaymentRepository;
    private final AppointmentService appointmentService;
    private final CurrentUserService currentUserService;

    public PendingAppointmentPaymentCompletionService(
            PendingAppointmentPaymentRepository pendingPaymentRepository,
            AppointmentService appointmentService,
            CurrentUserService currentUserService) {
        this.pendingPaymentRepository = pendingPaymentRepository;
        this.appointmentService = appointmentService;
        this.currentUserService = currentUserService;
    }

    @Transactional
    public PendingAppointmentPayment savePendingPayment(
            AppointmentRequestDTO request, BigDecimal amount) {

        PendingAppointmentPayment pending = new PendingAppointmentPayment();

        pending.setUser(currentUserService.getCurrentUser());
        pending.setPatientId(request.getPatientId());
        pending.setDoctorId(request.getDoctorId());
        pending.setStartAt(request.getStartAt());
        pending.setEndAt(request.getEndAt());
        pending.setReasonForVisit(request.getReasonForVisit() == null
                ? null : request.getReasonForVisit().trim());
        pending.setAppointmentType(request.getAppointmentType() == null
                ? AppointmentType.IN_PERSON : request.getAppointmentType());
        pending.setAmount(amount);

        return pendingPaymentRepository.save(pending);
    }

    @Transactional
    public void completeCapturedPayment(
            UUID pendingPaymentId,
            String transactionId,
            BigDecimal verifiedAmount) {

        PendingAppointmentPayment pending =
                pendingPaymentRepository.findByIdForUpdate(pendingPaymentId)
                        .orElseThrow(() -> new ResponseStatusException(
                                HttpStatus.NOT_FOUND,
                                "Pending appointment payment was not found."));

        User currentUser = currentUserService.getCurrentUser();

        if (!pending.getUser().getId().equals(currentUser.getId())) {
            throw new ResponseStatusException(
                    HttpStatus.NOT_FOUND,
                    "Pending appointment payment was not found.");
        }

        if (pending.isCompleted()) {
            if (!transactionId.equals(pending.getAuthorizeNetTransactionId())) {
                throw new ResponseStatusException(
                        HttpStatus.CONFLICT,
                        "This appointment has already been completed with another transaction.");
            }
            return;
        }

        if (pending.getAmount() == null
                || verifiedAmount == null
                || pending.getAmount().compareTo(verifiedAmount) != 0) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "The verified payment amount does not match the appointment fee.");
        }

        AppointmentRequestDTO request = new AppointmentRequestDTO();
        request.setPatientId(pending.getPatientId());
        request.setDoctorId(pending.getDoctorId());
        request.setStartAt(pending.getStartAt());
        request.setEndAt(pending.getEndAt());
        request.setReasonForVisit(pending.getReasonForVisit());
        request.setAppointmentType(pending.getAppointmentType());

        appointmentService.createPaidAppointment(
                request, transactionId, pending.getUser());

        pending.setAuthorizeNetTransactionId(transactionId);
        pending.setCompleted(true);

        pendingPaymentRepository.save(pending);
    }
}