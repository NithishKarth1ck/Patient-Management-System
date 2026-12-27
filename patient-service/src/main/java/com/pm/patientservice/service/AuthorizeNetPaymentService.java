package com.pm.patientservice.service;

import com.pm.authservice.model.User;
import com.pm.authservice.service.CurrentUserService;
import com.pm.patientservice.dto.AppointmentRequestDTO;
import com.pm.patientservice.model.Doctor;
import com.pm.patientservice.model.PendingAppointmentPayment;
import com.pm.patientservice.repository.DoctorRepository;
import com.pm.patientservice.repository.PendingAppointmentPaymentRepository;
import net.authorize.Environment;
import net.authorize.api.contract.v1.*;
import net.authorize.api.controller.GetHostedPaymentPageController;
import net.authorize.api.controller.GetTransactionDetailsController;
import net.authorize.api.controller.base.ApiOperationBase;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;

import java.math.BigDecimal;
import java.net.URI;
import java.util.Map;
import java.util.UUID;

@Service
public class AuthorizeNetPaymentService {

    private static final Logger log = LoggerFactory.getLogger(AuthorizeNetPaymentService.class);

    private static final String PAYMENT_URL =
            "https://test.authorize.net/payment/payment";

    private final DoctorRepository doctorRepository;
    private final PendingAppointmentPaymentRepository pendingPaymentRepository;
    private final PendingAppointmentPaymentCompletionService paymentCompletionService;
    private final AppointmentService appointmentService;
    private final CurrentUserService currentUserService;
    private final String apiLoginId;
    private final String transactionKey;
    private final String communicatorUrl;

    public AuthorizeNetPaymentService(
            DoctorRepository doctorRepository,
            PendingAppointmentPaymentRepository pendingPaymentRepository,
            PendingAppointmentPaymentCompletionService paymentCompletionService,
            AppointmentService appointmentService,
            CurrentUserService currentUserService,
            @Value("${authorizenet.api-login-id:}") String apiLoginId,
            @Value("${authorizenet.transaction-key:}") String transactionKey,
            @Value("${authorizenet.communicator-url:}") String communicatorUrl) {
        this.doctorRepository = doctorRepository;
        this.pendingPaymentRepository = pendingPaymentRepository;
        this.paymentCompletionService = paymentCompletionService;
        this.appointmentService = appointmentService;
        this.currentUserService = currentUserService;
        this.apiLoginId = apiLoginId;
        this.transactionKey = transactionKey;
        this.communicatorUrl = communicatorUrl;
    }

    public Map<String, Object> createHostedPayment(AppointmentRequestDTO request) {
        ensureConfigured();

        if (request.getPatientId() == null || request.getDoctorId() == null
                || request.getStartAt() == null || request.getEndAt() == null
                || !request.getStartAt().isBefore(request.getEndAt())) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                    "Patient, doctor and valid appointment times are required.");
        }

        appointmentService.validateAvailability(request);

        User user = currentUserService.getCurrentUser();
        Doctor doctor = doctorRepository.findByIdAndUser(request.getDoctorId(), user)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND, "Doctor not found."));

        BigDecimal amount = doctor.getConsultationFee();
        if (amount == null || amount.signum() <= 0) {
            throw new ResponseStatusException(HttpStatus.CONFLICT,
                    "This doctor has no valid consultation fee configured.");
        }

        PendingAppointmentPayment pending =
                paymentCompletionService.savePendingPayment(request, amount);

        String invoiceNumber = invoiceNumberFor(pending.getId());

        ApiOperationBase.setEnvironment(Environment.SANDBOX);
        ApiOperationBase.setMerchantAuthentication(createMerchantAuthentication());

        TransactionRequestType transactionRequest = new TransactionRequestType();
        transactionRequest.setTransactionType(
                TransactionTypeEnum.AUTH_CAPTURE_TRANSACTION.value());
        transactionRequest.setAmount(amount);

        OrderType order = new OrderType();
        order.setInvoiceNumber(invoiceNumber);
        order.setDescription("Appointment " + pending.getId());
        transactionRequest.setOrder(order);

        ArrayOfSetting hostedSettings = new ArrayOfSetting();
        hostedSettings.getSetting().add(createSetting(
                "hostedPaymentIFrameCommunicatorUrl",
                "{\"url\":\"" + communicatorUrl + "\"}"));
        String returnUrl = communicatorUrl.substring(0, communicatorUrl.lastIndexOf('/')) + "/";
        hostedSettings.getSetting().add(createSetting(
                "hostedPaymentReturnOptions",
                "{\"showReceipt\":false,\"url\":\"" + returnUrl
                        + "\",\"urlText\":\"Return to CarePoint\",\"cancelUrl\":\""
                        + returnUrl + "\",\"cancelUrlText\":\"Cancel\"}"));

        GetHostedPaymentPageRequest apiRequest = new GetHostedPaymentPageRequest();
        apiRequest.setTransactionRequest(transactionRequest);
        apiRequest.setHostedPaymentSettings(hostedSettings);

        GetHostedPaymentPageController controller =
                new GetHostedPaymentPageController(apiRequest);
        try {
            controller.execute();
        } catch (RuntimeException exception) {
            log.error("Authorize.Net hosted payment request failed: {}",
                    exception.getMessage(), exception);
            throw new ResponseStatusException(HttpStatus.BAD_GATEWAY,
                    "Authorize.Net could not create the hosted payment form.");
        }

        GetHostedPaymentPageResponse response = controller.getApiResponse();
        if (response == null) {
            log.error("Authorize.Net hosted payment request returned no response.");
            throw new ResponseStatusException(HttpStatus.BAD_GATEWAY,
                    "Authorize.Net could not create the hosted payment form.");
        }

        if (response.getMessages() != null) {
            log.info("Authorize.Net hosted payment response result: {}",
                    response.getMessages().getResultCode());
            response.getMessages().getMessage().forEach(message ->
                    log.warn("Authorize.Net hosted payment response: code={}, message={}",
                            message.getCode(), message.getText()));
        } else {
            log.error("Authorize.Net hosted payment response did not contain messages.");
        }

        if (response.getMessages() == null
                || response.getMessages().getResultCode() != MessageTypeEnum.OK
                || response.getToken() == null || response.getToken().isBlank()) {
            throw new ResponseStatusException(HttpStatus.BAD_GATEWAY,
                    "Authorize.Net could not create the hosted payment form.");
        }

        return Map.of(
                "paymentToken", response.getToken(),
                "paymentUrl", PAYMENT_URL,
                "pendingPaymentId", pending.getId().toString(),
                "amount", amount,
                "currency", "USD"
        );
    }

    public Map<String, String> verifyPayment(UUID pendingPaymentId, String transactionId) {
        ensureConfigured();

        if (transactionId == null || transactionId.isBlank()) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST, "Authorize.Net transaction ID is required.");
        }

        PendingAppointmentPayment pending = pendingPaymentRepository.findById(pendingPaymentId)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND, "Pending appointment payment was not found."));

        User currentUser = currentUserService.getCurrentUser();
        if (!pending.getUser().getId().equals(currentUser.getId())) {
            throw new ResponseStatusException(
                    HttpStatus.NOT_FOUND, "Pending appointment payment was not found.");
        }

        ApiOperationBase.setEnvironment(Environment.SANDBOX);
        ApiOperationBase.setMerchantAuthentication(createMerchantAuthentication());

        GetTransactionDetailsRequest request = new GetTransactionDetailsRequest();
        request.setMerchantAuthentication(createMerchantAuthentication());
        request.setTransId(transactionId);
        GetTransactionDetailsController controller =
                new GetTransactionDetailsController(request);
        controller.execute();

        GetTransactionDetailsResponse response = controller.getApiResponse();
        if (response == null || response.getMessages() == null
                || response.getMessages().getResultCode() != MessageTypeEnum.OK
                || response.getTransaction() == null) {
            throw new ResponseStatusException(HttpStatus.BAD_GATEWAY,
                    "Unable to verify the transaction with Authorize.Net.");
        }

        TransactionDetailsType transaction = response.getTransaction();
        String status = transaction.getTransactionStatus();
        boolean paymentCaptured = "capturedPendingSettlement".equalsIgnoreCase(status)
                || "settledSuccessfully".equalsIgnoreCase(status);

        String expectedInvoiceNumber = invoiceNumberFor(pendingPaymentId);
        BigDecimal verifiedAmount = transaction.getAuthAmount();

        if (!transactionId.equals(transaction.getTransId())
                || !"authCaptureTransaction".equalsIgnoreCase(transaction.getTransactionType())
                || !paymentCaptured
                || transaction.getOrder() == null
                || !expectedInvoiceNumber.equals(transaction.getOrder().getInvoiceNumber())
                || !("Appointment " + pendingPaymentId).equals(transaction.getOrder().getDescription())
                || verifiedAmount == null
                || pending.getAmount() == null
                || pending.getAmount().compareTo(verifiedAmount) != 0) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                    "The Authorize.Net transaction does not match this appointment payment.");
        }

        paymentCompletionService.completeCapturedPayment(
                pendingPaymentId, transactionId, verifiedAmount);

        return Map.of(
                "status", "verified",
                "message", "Payment verified and appointment booked."
        );
    }

    private MerchantAuthenticationType createMerchantAuthentication() {
        MerchantAuthenticationType authentication = new MerchantAuthenticationType();
        authentication.setName(apiLoginId);
        authentication.setTransactionKey(transactionKey);
        return authentication;
    }

    private SettingType createSetting(String name, String value) {
        SettingType setting = new SettingType();
        setting.setSettingName(name);
        setting.setSettingValue(value);
        return setting;
    }

    private String invoiceNumberFor(UUID pendingPaymentId) {
        return pendingPaymentId.toString().replace("-", "").substring(0, 20);
    }

    private void ensureConfigured() {
        if (apiLoginId.isBlank() || transactionKey.isBlank()) {
            throw new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE,
                    "Authorize.Net Sandbox credentials are not configured.");
        }
        boolean validCommunicatorUrl = false;

        if (!communicatorUrl.isBlank()) {
            try {
                URI uri = URI.create(communicatorUrl);
                String scheme = uri.getScheme();
                String host = uri.getHost();

                boolean isHttps = "https".equalsIgnoreCase(scheme);
                boolean isLocalHttp = "http".equalsIgnoreCase(scheme)
                        && ("localhost".equalsIgnoreCase(host) || "127.0.0.1".equals(host));

                validCommunicatorUrl = isHttps || isLocalHttp;
            } catch (IllegalArgumentException ignored) {
                // Invalid URL; keep the configuration check failed.
            }
        }

        if (!validCommunicatorUrl) {
            throw new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE,
                    "The Authorize.Net iframe communicator URL must use HTTPS, except for localhost development.");
        }
    }
}