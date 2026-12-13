package com.pm.patientservice.controller;

import com.pm.patientservice.dto.AppointmentRequestDTO;
import com.pm.patientservice.dto.RazorpayPaymentVerificationDTO;
import com.pm.patientservice.service.RazorpayPaymentService;
import com.razorpay.RazorpayException;
import com.razorpay.Utils;
import jakarta.validation.Valid;
import org.json.JSONObject;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

import java.util.Map;

@RestController
@RequestMapping("/api/appointments/payments")
public class AppointmentPaymentController {
    private final RazorpayPaymentService paymentService;
    private final String webhookSecret;

    public AppointmentPaymentController(
            RazorpayPaymentService paymentService,
            @Value("${razorpay.webhook-secret:}") String webhookSecret) {
        this.paymentService = paymentService;
        this.webhookSecret = webhookSecret;
    }

    @PostMapping("/checkout")
    public ResponseEntity<Map<String, Object>> createOrder(@Valid @RequestBody AppointmentRequestDTO request) {
        return ResponseEntity.ok(paymentService.createOrder(request));
    }

    @PostMapping("/verify")
    public ResponseEntity<Map<String, String>> verifyPayment(
            @Valid @RequestBody RazorpayPaymentVerificationDTO verification) {
        return ResponseEntity.ok(paymentService.verifyCheckoutPayment(verification));
    }

    @PostMapping("/razorpay/webhook")
    public ResponseEntity<String> razorpayWebhook(
            @RequestBody String payload,
            @RequestHeader(value = "X-Razorpay-Signature", required = false) String signature) {
        if (webhookSecret.isBlank()) {
            throw new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE,
                    "Razorpay webhook secret is not configured.");
        }
        if (signature == null || signature.isBlank()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Missing Razorpay webhook signature.");
        }

        try {
            if (!Utils.verifyWebhookSignature(payload, signature, webhookSecret)) {
                throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                        "Invalid Razorpay webhook signature.");
            }
        } catch (RazorpayException ex) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                    "Unable to verify Razorpay webhook signature.", ex);
        }

        JSONObject event = new JSONObject(payload);
        if (!"payment.captured".equals(event.optString("event"))) {
            return ResponseEntity.ok("Event ignored.");
        }

        JSONObject paymentEntity = event.getJSONObject("payload")
                .getJSONObject("payment")
                .getJSONObject("entity");
        String orderId = paymentEntity.optString("order_id");
        String paymentId = paymentEntity.optString("id");
        if (orderId.isBlank() || paymentId.isBlank()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                    "The captured payment event is missing its order or payment ID.");
        }

        paymentService.handleCapturedPayment(orderId, paymentId);
        return ResponseEntity.ok("Captured payment processed.");
    }
}
