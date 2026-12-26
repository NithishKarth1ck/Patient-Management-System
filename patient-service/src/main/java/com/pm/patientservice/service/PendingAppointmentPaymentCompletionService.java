package com.pm.patientservice.service;

import com.pm.patientservice.dto.AppointmentRequestDTO;
import com.pm.patientservice.model.AppointmentType;
import com.pm.patientservice.model.PendingAppointmentPayment;
import com.pm.patientservice.repository.PendingAppointmentPaymentRepository;
import com.pm.authservice.service.CurrentUserService;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.http.HttpStatus;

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
    public void savePendingPayment(String orderId, AppointmentRequestDTO request, long amountInPaise) {
        PendingAppointmentPayment pending = new PendingAppointmentPayment();
        pending.setUser(currentUserService.getCurrentUser());
        pending.setRazorpayOrderId(orderId);
        pending.setPatientId(request.getPatientId());
        pending.setDoctorId(request.getDoctorId());
        pending.setStartAt(request.getStartAt());
        pending.setEndAt(request.getEndAt());
        pending.setReasonForVisit(request.getReasonForVisit() == null
                ? null : request.getReasonForVisit().trim());
        pending.setAppointmentType(request.getAppointmentType() == null
                ? AppointmentType.IN_PERSON : request.getAppointmentType());
        pending.setAmountInPaise(amountInPaise);
        pendingPaymentRepository.save(pending);
    }

    @Transactional
    public void completeCapturedPayment(String orderId, String paymentId, long amountInPaise) {
        PendingAppointmentPayment pending = pendingPaymentRepository.findByRazorpayOrderIdForUpdate(orderId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND,
                        "No pending appointment was found for this Razorpay order."));

        if (pending.isCompleted()) {
            if (!paymentId.equals(pending.getRazorpayPaymentId())) {
                throw new ResponseStatusException(HttpStatus.CONFLICT,
                        "This appointment order has already been completed with another payment.");
            }
            return;
        }

        if (pending.getAmountInPaise() == null || pending.getAmountInPaise() != amountInPaise) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                    "The captured payment amount does not match the appointment fee.");
        }

        AppointmentRequestDTO request = new AppointmentRequestDTO();
        request.setPatientId(pending.getPatientId());
        request.setDoctorId(pending.getDoctorId());
        request.setStartAt(pending.getStartAt());
        request.setEndAt(pending.getEndAt());
        request.setReasonForVisit(pending.getReasonForVisit());
        request.setAppointmentType(pending.getAppointmentType());

        appointmentService.createPaidAppointment(request, paymentId, pending.getUser());
        pending.setRazorpayPaymentId(paymentId);
        pending.setCompleted(true);
        pendingPaymentRepository.save(pending);
    }
}
