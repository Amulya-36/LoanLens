package com.amulya.loaneligibilitysystem.config;

import io.swagger.v3.oas.annotations.OpenAPIDefinition;
import io.swagger.v3.oas.annotations.enums.SecuritySchemeType;
import io.swagger.v3.oas.annotations.info.Info;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.security.SecurityScheme;
import org.springframework.context.annotation.Configuration;

// Describes the API page (title) and adds an "Authorize" button where a JWT can be pasted.
// This class has no logic: the annotations are read by springdoc when it builds the page.
@Configuration
@OpenAPIDefinition(
        info = @Info(
                title = "LoanLens API",
                version = "1.0",
                description = "Loan eligibility and approval. Log in with POST /auth/login, "
                        + "copy the accessToken, click Authorize and paste it."),
        security = @SecurityRequirement(name = "bearerAuth"))
@SecurityScheme(
        name = "bearerAuth",
        type = SecuritySchemeType.HTTP,
        scheme = "bearer",
        bearerFormat = "JWT")
public class OpenApiConfig {
}