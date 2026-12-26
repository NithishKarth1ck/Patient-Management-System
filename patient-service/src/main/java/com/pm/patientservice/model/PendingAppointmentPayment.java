package com.pm.patientservice.model;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.Setter;

import com.pm.authservice.model.User;

import java.time.LocalDateTime;
import java.util.UUID;


@Getter
@Setter
@Entity
@Table(name = "pending_appointment_payments", indexes = {
        @Index(name = "idx_pending_appointment_order", columnList = "razorpay_order_id", unique = true)
})
public class PendingAppointmentPayment {
    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "user_id", nullable = false)
    private User user;

    @Column(name = "razorpay_order_id", nullable = false, unique = true, length = 100)
    private String razorpayOrderId;

    @Column(name = "patient_id", nullable = false)
    private UUID patientId;

    @Column(name = "doctor_id", nullable = false)
    private UUID doctorId;

    @Column(name = "start_at", nullable = false)
    private LocalDateTime startAt;

    @Column(name = "end_at", nullable = false)
    private LocalDateTime endAt;

    @Column(name = "reason_for_visit", length = 1000)
    private String reasonForVisit;

    @Enumerated(EnumType.STRING)
    @Column(name = "appointment_type", nullable = false, length = 30)
    private AppointmentType appointmentType = AppointmentType.IN_PERSON;

    @Column(name = "amount_in_paise", nullable = false)
    private Long amountInPaise;

    @Column(name = "razorpay_payment_id", unique = true, length = 100)
    private String razorpayPaymentId;

    @Column(nullable = false)
    private boolean completed = false;

    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;

    @PrePersist
    void onCreate() {
        if (createdAt == null) {
            createdAt = LocalDateTime.now();
        }
        if (appointmentType == null) {
            appointmentType = AppointmentType.IN_PERSON;
        }
    }
}
