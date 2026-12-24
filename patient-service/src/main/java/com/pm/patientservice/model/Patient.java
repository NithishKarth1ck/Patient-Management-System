package com.pm.patientservice.model;

import com.pm.authservice.model.User;
import com.fasterxml.jackson.annotation.JsonIgnore;
import jakarta.persistence.*;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotNull;
import jakarta.persistence.UniqueConstraint;
import lombok.Getter;
import lombok.Setter;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;


@Setter
@Getter
@Entity
@Table(name = "patients", 
       uniqueConstraints = {@UniqueConstraint(name = "uk_patient_user_email",
       columnNames = {"user_id", "email"})})
public class Patient {
    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "user_id", nullable = false)
    private User user;

    @NotNull
    @Column(nullable = false, length = 100)
    private String firstName;

    @NotNull
    @Column(nullable = false, length = 100)
    private String lastName;

    @Column(length = 30)
    private String gender;

    @Column(name = "patient_category", nullable = false, length = 30)
    private String patientCategory = "GENERAL";

    @NotNull
    @Email
    @Column(nullable = false)
    private String email;

    @NotNull
    @Column(nullable = false, length = 30)
    private String phone;

    @NotNull
    @Column(nullable = false)
    private LocalDate dateOfBirth;

    @NotNull
    @Column(nullable = false, length = 500)
    private String address;

    @NotNull
    @Column(nullable = false)
    private LocalDate registeredDate;

    @Column(length = 10)
    private String bloodGroup;

    @Column(name = "emergency_contact_name", length = 120)
    private String emergencyContactName;

    @Column(name = "emergency_contact_phone", length = 30)
    private String emergencyContactPhone;

    @Column(name = "emergency_contact_relation", length = 60)
    private String emergencyContactRelation;

    @Column(columnDefinition = "TEXT")
    private String medicalHistory;

    @Column(columnDefinition = "TEXT")
    private String allergies;

    @Column(columnDefinition = "TEXT")
    private String currentMedications;

    @JsonIgnore
    @OneToMany(mappedBy = "patient", cascade = CascadeType.ALL, orphanRemoval = false,
            fetch = FetchType.LAZY)
    private List<Appointment> appointments = new ArrayList<>();

    @PrePersist
    void onCreate() {
        if (registeredDate == null) registeredDate = LocalDate.now();
    }
}
