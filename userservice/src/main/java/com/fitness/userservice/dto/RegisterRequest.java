package com.fitness.userservice.dto;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.Data;

@Data
public class RegisterRequest {
    @NotBlank(message = "Required Email")
    @Email(message = "Email Format invalid")
    private String email;

    @NotBlank(message = "Required Password")
    @Size(min = 6, message = "Password min 6 characters")
    private String password;
    private String fname;
    private String lname;
}
