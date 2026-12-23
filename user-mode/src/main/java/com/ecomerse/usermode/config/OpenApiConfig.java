package com.ecomerse.usermode.config;

import io.swagger.v3.oas.annotations.OpenAPIDefinition;
import io.swagger.v3.oas.annotations.info.Info;
import org.springframework.context.annotation.Configuration;

@Configuration
@OpenAPIDefinition(
        info = @Info(
                title = "Zestora User-Mode API",
                version = "1.0",
                description = "API Documentation for User-Mode"
        )
)
public class OpenApiConfig {
}
