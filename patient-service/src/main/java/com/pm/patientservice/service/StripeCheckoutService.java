package com.pm.patientservice.service;

import com.pm.patientservice.dto.AppointmentRequestDTO;
import com.pm.patientservice.model.Doctor;
import com.pm.patientservice.repository.DoctorRepository;
import com.pm.patientservice.repository.PatientRepository;
import com.stripe.Stripe;
import com.stripe.exception.StripeException;
import com.stripe.model.checkout.Session;
import com.stripe.param.checkout.SessionCreateParams;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;

import java.math.BigDecimal;
import java.util.Map;

@Service
public class StripeCheckoutService {
    private final DoctorRepository doctorRepository;
    private final PatientRepository patientRepository;
    private final AppointmentService appointmentService;
    private final String stripeSecretKey;
    private final String frontendOrigin;

    public StripeCheckoutService(DoctorRepository doctors, PatientRepository patients, AppointmentService appointmentService,
            @Value("${STRIPE_SECRET_KEY:}") String stripeSecretKey,
            @Value("${FRONTEND_ORIGIN:http://localhost:3000}") String frontendOrigin) {
        this.doctorRepository = doctors;
        this.patientRepository = patients;
        this.appointmentService = appointmentService;
        this.stripeSecretKey = stripeSecretKey;
        this.frontendOrigin = frontendOrigin.replaceAll("/+$", "");
    }

    public Map<String, String> createCheckout(AppointmentRequestDTO request) {
        if (stripeSecretKey.isBlank()) {
            throw new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE,
                    "Stripe is not configured. Set STRIPE_SECRET_KEY on the backend.");
        }
        if (request.getPatientId() == null || request.getDoctorId() == null
                || request.getStartAt() == null || request.getEndAt() == null
                || !request.getStartAt().isBefore(request.getEndAt())) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Patient, doctor and valid appointment times are required.");
        }
        appointmentService.validateAvailability(request);
        if (!patientRepository.existsById(request.getPatientId())) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Patient not found.");
        }
        Doctor doctor = doctorRepository.findById(request.getDoctorId())
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Doctor not found."));
        if (!doctor.isActive()) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "This doctor is not accepting appointments.");
        }
        String reason = request.getReasonForVisit() == null ? "" : request.getReasonForVisit().trim();
        if (reason.length() > 500) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Reason for visit must be 500 characters or fewer for Stripe metadata.");
        }
        BigDecimal fee = doctor.getConsultationFee();
        if (fee == null || fee.signum() <= 0) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "This doctor has no valid consultation fee configured.");
        }

        Stripe.apiKey = stripeSecretKey;
        String doctorName = "Dr. " + doctor.getFirstName() + " " + doctor.getLastName();
        SessionCreateParams.Builder params = SessionCreateParams.builder()
                .setMode(SessionCreateParams.Mode.PAYMENT)
                .setSuccessUrl(frontendOrigin + "/?payment=success&session_id={CHECKOUT_SESSION_ID}")
                .setCancelUrl(frontendOrigin + "/?payment=cancelled")
                .addLineItem(SessionCreateParams.LineItem.builder()
                        .setQuantity(1L)
                        .setPriceData(SessionCreateParams.LineItem.PriceData.builder()
                                .setCurrency("inr")
                                .setUnitAmount(fee.movePointRight(2).longValueExact())
                                .setProductData(SessionCreateParams.LineItem.PriceData.ProductData.builder()
                                        .setName("Consultation with " + doctorName)
                                        .build())
                                .build())
                        .build())
                .putMetadata("patientId", request.getPatientId().toString())
                .putMetadata("doctorId", request.getDoctorId().toString())
                .putMetadata("startAt", request.getStartAt().toString())
                .putMetadata("endAt", request.getEndAt().toString())
                .putMetadata("appointmentType", request.getAppointmentType() == null ? "IN_PERSON" : request.getAppointmentType().name())
                .putMetadata("reasonForVisit", request.getReasonForVisit() == null ? "" : request.getReasonForVisit().trim());

        try {
            Session session = Session.create(params.build());
            return Map.of("checkoutUrl", session.getUrl(), "sessionId", session.getId());
        } catch (StripeException | ArithmeticException ex) {
            throw new ResponseStatusException(HttpStatus.BAD_GATEWAY, "Unable to start Stripe Checkout.", ex);
        }
    }
}
