package com.ecomerse.merchantmode.dto.productdto;

import com.ecomerse.merchantmode.status.ProductStatus;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;

import java.math.BigDecimal;

public record UpdateProductRequest(
        @NotNull String productName,
        @NotNull @Positive BigDecimal productPrice,
        @NotNull String description,
        @NotNull ProductStatus status
) {
}
