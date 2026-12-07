package com.pm.patientservice.model;

import com.fasterxml.jackson.annotation.JsonIgnore;
import jakarta.persistence.*;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotNull;
import lombok.Getter;
import lombok.Setter;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

@Setter
@Getter
@Entity
@Table(name = "patients")
public class Patient {
    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @NotNull
    @Column(nullable = false, length = 100)
    private String firstName;

    @NotNull
    @Column(nullable = false, length = 100)
    private String lastName;

    @Column(length = 30)
    private String gender;

    @NotNull
    @Email
    @Column(unique = true, nullable = false)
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

    @Embedded
    @AttributeOverrides({
            @AttributeOverride(name = "name", column = @Column(name = "emergency_contact_name", length = 120)),
            @AttributeOverride(name = "phone", column = @Column(name = "emergency_contact_phone", length = 30)),
            @AttributeOverride(name = "relation", column = @Column(name = "emergency_contact_relation", length = 60))
    })
    private EmergencyContact emergencyContact;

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