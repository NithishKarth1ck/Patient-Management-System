package com.pm.authservice.dto;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
public class RegisterRequestDTO {
    @NotBlank(message = "First name should not be blank")
    @Size(max = 100)
    private String firstName;

    @NotBlank(message = "Last name should not be blank")
    @Size(max = 100)
    private String lastName;

    @Size(max = 30)
    private String gender;

    @Email(message = "Enter a valid email")
    @NotBlank(message = "Email should not be blank")
    private String email;

    @NotBlank(message = "Password should not be blank")
    @Size(min = 8, message = "Password must be at least 8 characters")
    @Pattern(
            regexp = "^(?=.*[a-z])(?=.*[A-Z])(?=.*\\d).+$",
            message = "Password must include at least one lowercase letter, one uppercase letter, and one number. Special characters are allowed."
    )
    private String password;

    @NotBlank(message = "CAPTCHA token should not be blank")
    private String captchaToken;
}
