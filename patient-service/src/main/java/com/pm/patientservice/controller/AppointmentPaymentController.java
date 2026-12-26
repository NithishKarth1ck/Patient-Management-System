package com.pm.patientservice.controller;

import com.pm.patientservice.dto.AppointmentRequestDTO;
import com.pm.patientservice.dto.AuthorizeNetPaymentVerificationDTO;
import com.pm.patientservice.service.AuthorizeNetPaymentService;
import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.Map;
import java.util.UUID;

@RestController
@RequestMapping("/api/appointments/payments")
public class AppointmentPaymentController {

    private final AuthorizeNetPaymentService paymentService;

    public AppointmentPaymentController(AuthorizeNetPaymentService paymentService) {
        this.paymentService = paymentService;
    }

    @PostMapping("/checkout")
    public ResponseEntity<Map<String, Object>> createHostedPayment(
            @Valid @RequestBody AppointmentRequestDTO request) {
        return ResponseEntity.ok(paymentService.createHostedPayment(request));
    }

    @PostMapping("/verify")
    public ResponseEntity<Map<String, String>> verifyPayment(
            @Valid @RequestBody AuthorizeNetPaymentVerificationDTO verification) {
        return ResponseEntity.ok(paymentService.verifyPayment(
                verification.getPendingPaymentId(), verification.getTransactionId()));
    }
}