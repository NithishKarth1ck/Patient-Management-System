package com.pm.patientservice.dto;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.Getter;
import lombok.Setter;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;

@Getter
@Setter
public class DoctorRequestDTO {
    @NotBlank
    @Size(max = 100)
    private String firstName;

    @NotBlank
    @Size(max = 100)
    private String lastName;

    @NotBlank
    @Size(max = 150)
    private String qualification;

    @NotBlank
    @Size(max = 100)
    private String specialization;

    @Email
    @Size(max = 255)
    private String email;

    @NotBlank
    @Size(max = 30)
    private String phone;

    @NotNull
    @Min(0)
    private Integer yearsOfExperience;

    @NotNull
    @DecimalMin("0.00")
    private BigDecimal consultationFee;

    private List<@NotBlank @Size(max = 60) String> languages = new ArrayList<>();
}
