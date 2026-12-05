package com.gstech.saas.platform.demo.dto;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/** Public "Book a demo" form. {@code website} is a honeypot: real users leave it empty. */
public record DemoRequestCreate(
        @NotBlank @Size(max = 150) String name,
        @NotBlank @Email @Size(max = 255) String email,
        @Size(max = 50) String phone,
        @NotBlank @Size(max = 255) String companyName,
        @Min(1) @Max(100000) Integer unitCount,
        @Size(max = 2000) String message,
        String website
) {}
