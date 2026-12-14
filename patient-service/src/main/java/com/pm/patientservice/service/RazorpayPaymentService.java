package com.pm.patientservice.service;

import com.pm.patientservice.dto.AppointmentRequestDTO;
import com.pm.patientservice.dto.RazorpayPaymentVerificationDTO;
import com.pm.patientservice.model.Doctor;
import com.pm.patientservice.repository.DoctorRepository;
import com.razorpay.Order;
import com.razorpay.Payment;
import com.razorpay.RazorpayClient;
import com.razorpay.RazorpayException;
import com.razorpay.Utils;
import org.json.JSONObject;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;

import java.math.BigDecimal;
import java.util.Map;
import java.util.UUID;

@Service
public class RazorpayPaymentService {
    private static final Logger log = LoggerFactory.getLogger(RazorpayPaymentService.class);
    private final DoctorRepository doctorRepository;
    private final AppointmentService appointmentService;
    private final PendingAppointmentPaymentCompletionService paymentCompletionService;
    private final String keyId;
    private final String keySecret;

    public RazorpayPaymentService(
            DoctorRepository doctorRepository,
            AppointmentService appointmentService,
            PendingAppointmentPaymentCompletionService paymentCompletionService,
            @Value("${razorpay.key-id:}") String keyId,
            @Value("${razorpay.key-secret:}") String keySecret) {
        this.doctorRepository = doctorRepository;
        this.appointmentService = appointmentService;
        this.paymentCompletionService = paymentCompletionService;
        this.keyId = keyId;
        this.keySecret = keySecret;
    }

    public Map<String, Object> createOrder(AppointmentRequestDTO request) {
        ensureConfigured();
        if (request.getPatientId() == null || request.getDoctorId() == null
                || request.getStartAt() == null || request.getEndAt() == null
                || !request.getStartAt().isBefore(request.getEndAt())) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                    "Patient, doctor and valid appointment times are required.");
        }

        appointmentService.validateAvailability(request);
        Doctor doctor = doctorRepository.findById(request.getDoctorId())
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Doctor not found."));
        if (!doctor.isActive()) {
            throw new ResponseStatusException(HttpStatus.CONFLICT,
                    "This doctor is not accepting appointments.");
        }

        BigDecimal fee = doctor.getConsultationFee();
        if (fee == null || fee.signum() <= 0) {
            throw new ResponseStatusException(HttpStatus.CONFLICT,
                    "This doctor has no valid consultation fee configured.");
        }

        final long amountInPaise;
        try {
            amountInPaise = fee.movePointRight(2).longValueExact();
        } catch (ArithmeticException ex) {
            throw new ResponseStatusException(HttpStatus.CONFLICT,
                    "The doctor's consultation fee is invalid for payment.", ex);
        }

        try {
            RazorpayClient client = createClient();
            String receipt = "apt_" + UUID.randomUUID().toString().replace("-", "").substring(0, 24);
            JSONObject orderRequest = new JSONObject();
            orderRequest.put("amount", amountInPaise);
            orderRequest.put("currency", "INR");
            orderRequest.put("receipt", receipt);
            orderRequest.put("notes", new JSONObject().put("purpose", "patient_appointment"));

            Order order = client.orders.create(orderRequest);
            String orderId = order.get("id");
            paymentCompletionService.savePendingPayment(orderId, request, amountInPaise);

            String doctorName = "Dr. " + doctor.getFirstName() + " " + doctor.getLastName();
            return Map.of(
                    "keyId", keyId,
                    "orderId", orderId,
                    "amount", amountInPaise,
                    "currency", "INR",
                    "name", "CarePoint",
                    "description", "Appointment with " + doctorName
            );
        } catch (RazorpayException ex) {
            // Keep provider diagnostics in backend logs; never expose provider details or credentials to clients.
            log.error("Razorpay order creation failed. Provider exception follows.", ex);
            throw new ResponseStatusException(HttpStatus.BAD_GATEWAY,
                    "Unable to create Razorpay order. Check the backend logs for the provider error.", ex);
        }
    }

    public Map<String, String> verifyCheckoutPayment(RazorpayPaymentVerificationDTO verification) {
        ensureConfigured();
        try {
            JSONObject attributes = new JSONObject();
            attributes.put("razorpay_order_id", verification.getRazorpayOrderId());
            attributes.put("razorpay_payment_id", verification.getRazorpayPaymentId());
            attributes.put("razorpay_signature", verification.getRazorpaySignature());

            if (!Utils.verifyPaymentSignature(attributes, keySecret)) {
                throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                        "Razorpay payment signature verification failed.");
            }

            completeCapturedPayment(verification.getRazorpayOrderId(), verification.getRazorpayPaymentId());
            return Map.of("status", "verified", "message", "Payment verified and appointment booked.");
        } catch (RazorpayException ex) {
            throw new ResponseStatusException(HttpStatus.BAD_GATEWAY,
                    "Unable to verify the Razorpay payment with the payment provider.", ex);
        }
    }

    public void handleCapturedPayment(String orderId, String paymentId) {
        ensureConfigured();
        try {
            completeCapturedPayment(orderId, paymentId);
        } catch (RazorpayException ex) {
            throw new ResponseStatusException(HttpStatus.BAD_GATEWAY,
                    "Unable to verify the captured Razorpay payment.", ex);
        }
    }

    private void completeCapturedPayment(String orderId, String paymentId) throws RazorpayException {
        RazorpayClient client = createClient();
        Order order = client.orders.fetch(orderId);
        Payment payment = client.payments.fetch(paymentId);

        String paymentOrderId = payment.get("order_id");
        String paymentStatus = payment.get("status");
        Boolean captured = payment.get("captured");
        Number orderAmount = order.get("amount");
        Number paymentAmount = payment.get("amount");
        String orderCurrency = order.get("currency");
        String paymentCurrency = payment.get("currency");

        if (orderAmount == null || paymentAmount == null) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                    "The Razorpay order or payment is missing its amount.");
        }

        // Some Razorpay accounts use manual capture. Capture an authorized payment
        // before creating the appointment; never treat authorization alone as payment.
        if ("authorized".equalsIgnoreCase(paymentStatus) && !Boolean.TRUE.equals(captured)) {
            JSONObject captureRequest = new JSONObject();
            captureRequest.put("amount", paymentAmount.longValue());
            captureRequest.put("currency", "INR");
            payment = client.payments.capture(paymentId, captureRequest);
            paymentStatus = payment.get("status");
            captured = payment.get("captured");
            paymentAmount = payment.get("amount");
            order = client.orders.fetch(orderId);
        }

        String orderStatus = order.get("status");
        if (!orderId.equals(paymentOrderId)
                || !"captured".equalsIgnoreCase(paymentStatus)
                || !Boolean.TRUE.equals(captured)
                || paymentAmount == null
                || orderAmount.longValue() != paymentAmount.longValue()
                || !"paid".equalsIgnoreCase(orderStatus)
                || !"INR".equalsIgnoreCase(orderCurrency)
                || !"INR".equalsIgnoreCase(paymentCurrency)) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                    "The Razorpay payment is not captured or does not match the order.");
        }

        paymentCompletionService.completeCapturedPayment(orderId, paymentId, paymentAmount.longValue());
    }

    private void ensureConfigured() {
        if (keyId.isBlank() || keySecret.isBlank()) {
            throw new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE,
                    "Razorpay is not configured. Set RAZORPAY_KEY_ID and RAZORPAY_KEY_SECRET on the backend.");
        }
    }

    private RazorpayClient createClient() throws RazorpayException {
        return new RazorpayClient(keyId, keySecret);
    }
}
