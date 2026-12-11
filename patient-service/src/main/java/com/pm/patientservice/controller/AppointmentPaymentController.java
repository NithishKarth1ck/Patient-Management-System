package com.pm.patientservice.controller;

import com.pm.patientservice.dto.AppointmentRequestDTO;
import com.pm.patientservice.model.AppointmentType;
import com.pm.patientservice.service.AppointmentService;
import com.pm.patientservice.service.StripeCheckoutService;
import com.stripe.exception.SignatureVerificationException;
import com.stripe.model.Event;
import com.stripe.model.StripeObject;
import com.stripe.model.checkout.Session;
import com.stripe.net.Webhook;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDateTime;
import java.util.Map;

@RestController
@RequestMapping("/api/appointments/payments")
public class AppointmentPaymentController {
    private final StripeCheckoutService checkoutService;
    private final AppointmentService appointmentService;
    private final String webhookSecret;

    public AppointmentPaymentController(StripeCheckoutService checkoutService, AppointmentService appointmentService,
            @Value("${stripe.webhook-secret:}") String webhookSecret) {
        this.checkoutService = checkoutService;
        this.appointmentService = appointmentService;
        this.webhookSecret = webhookSecret;
    }

    @PostMapping("/checkout")
    public ResponseEntity<Map<String, String>> createCheckout(@RequestBody AppointmentRequestDTO request) {
        return ResponseEntity.ok(checkoutService.createCheckout(request));
    }

    @PostMapping("/stripe/webhook")
    public ResponseEntity<String> stripeWebhook(@RequestBody String payload,
            @RequestHeader("Stripe-Signature") String signature) {
        if (webhookSecret.isBlank()) {
            return ResponseEntity.status(HttpStatus.SERVICE_UNAVAILABLE).body("Webhook secret is not configured.");
        }
        final Event event;
        try {
            event = Webhook.constructEvent(payload, signature, webhookSecret);
        } catch (SignatureVerificationException | IllegalArgumentException ex) {
            return ResponseEntity.badRequest().body("Invalid Stripe webhook signature or payload.");
        }

        if (!"checkout.session.completed".equals(event.getType())) {
            return ResponseEntity.ok("Event ignored.");
        }
        StripeObject stripeObject = event.getDataObjectDeserializer().getObject().orElse(null);
        if (!(stripeObject instanceof Session session) || !"paid".equals(session.getPaymentStatus())) {
            return ResponseEntity.ok("Checkout is not paid; no appointment created.");
        }

        Map<String, String> metadata = session.getMetadata();
        try {
            AppointmentRequestDTO request = new AppointmentRequestDTO();
            request.setPatientId(java.util.UUID.fromString(metadata.get("patientId")));
            request.setDoctorId(java.util.UUID.fromString(metadata.get("doctorId")));
            request.setStartAt(LocalDateTime.parse(metadata.get("startAt")));
            request.setEndAt(LocalDateTime.parse(metadata.get("endAt")));
            request.setReasonForVisit(metadata.get("reasonForVisit"));
            request.setAppointmentType(AppointmentType.valueOf(metadata.getOrDefault("appointmentType", "IN_PERSON")));
            appointmentService.createPaidAppointment(request, session.getId());
            return ResponseEntity.ok("Payment verified; appointment processed.");
        } catch (RuntimeException ex) {
            // A 5xx response makes Stripe retry. Session-ID uniqueness and repository lookup
            // protect against creating the same appointment twice on repeated deliveries.
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR).body("Unable to process paid appointment.");
        }
    }
}
