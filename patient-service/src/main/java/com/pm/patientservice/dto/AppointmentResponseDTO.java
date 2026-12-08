package com.pm.patientservice.dto;

import com.pm.patientservice.model.AppointmentStatus;
import com.pm.patientservice.model.AppointmentType;
import lombok.Getter;
import lombok.Setter;

import java.time.LocalDateTime;

@Getter
@Setter
public class AppointmentResponseDTO {
    private String id;
    private String patientId;
    private String patientName;
    private String doctorId;
    private String doctorName;
    private String doctorSpecialization;
    private LocalDateTime startAt;
    private LocalDateTime endAt;
    private AppointmentStatus status;
    private String reasonForVisit;
    private AppointmentType appointmentType;
}
