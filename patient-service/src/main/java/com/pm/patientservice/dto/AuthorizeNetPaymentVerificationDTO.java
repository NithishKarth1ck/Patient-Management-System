package com.pm.patientservice.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import java.util.UUID;
import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
public class AuthorizeNetPaymentVerificationDTO {

  @NotNull private UUID pendingPaymentId;

  @NotBlank private String transactionId;
}
