package com.pm.patientservice.model;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.pm.authservice.model.User;
import jakarta.persistence.*;
import jakarta.validation.constraints.NotNull;
import org.hibernate.annotations.Check;
import lombok.Getter;
import lombok.Setter;
import java.time.LocalDateTime;
import java.util.UUID;

@Getter
@Setter
@Entity
@Check(name = "chk_appointment_time_range", constraints = "end_at > start_at")
@Table(name = "appointments", indexes = {
        @Index(name = "idx_appointment_doctor_start", columnList = "doctor_id,start_at"),
        @Index(name = "idx_appointment_patient_start", columnList = "patient_id,start_at")
})
public class Appointment {
    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "user_id", nullable = false)
    private User user;

    // Keep relational references; display patient/doctor names through their profile records.
    @NotNull
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "patient_id", nullable = false)
    @JsonIgnoreProperties({"appointments", "hibernateLazyInitializer", "handler"})
    private Patient patient;

    @NotNull
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "doctor_id", nullable = false)
    @JsonIgnoreProperties({"appointments", "availability", "hibernateLazyInitializer", "handler"})
    private Doctor doctor;

    @NotNull
    @Column(name = "start_at", nullable = false)
    private LocalDateTime startAt;

    @NotNull
    @Column(name = "end_at", nullable = false)
    private LocalDateTime endAt;

    @NotNull
    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private AppointmentStatus status = AppointmentStatus.BOOKED;

    @Column(length = 1000)
    private String reasonForVisit;

    @NotNull
    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 30)
    private AppointmentType appointmentType = AppointmentType.IN_PERSON;

    @Column(name = "payment_id", unique = true, length = 100)
    private String paymentId;

    @Column(nullable = false, updatable = false)
    private LocalDateTime createdAt;

    @PrePersist
    void onCreate() {
        if (createdAt == null) createdAt = LocalDateTime.now();
        if (status == null) status = AppointmentStatus.BOOKED;
        if (appointmentType == null) appointmentType = AppointmentType.IN_PERSON;
    }
}