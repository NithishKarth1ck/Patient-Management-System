package com.pm.patientservice.dto;

import java.math.BigDecimal;
import java.util.List;
import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
public class DoctorResponseDTO {
  private String id;
  private String firstName;
  private String lastName;
  private String qualification;
  private String specialization;
  private String email;
  private String phone;
  private Integer yearsOfExperience;
  private BigDecimal consultationFee;
  private List<String> languages;
  private boolean active;
}
