package com.pm.patientservice.dto;

import com.pm.patientservice.model.AppointmentType;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.time.LocalDateTime;
import java.util.UUID;
import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
public class AppointmentRequestDTO {
  @NotNull private UUID patientId;

  @NotNull private UUID doctorId;

  @NotNull private LocalDateTime startAt;

  @NotNull private LocalDateTime endAt;

  @Size(max = 1000)
  private String reasonForVisit;

  private AppointmentType appointmentType = AppointmentType.IN_PERSON;
}
