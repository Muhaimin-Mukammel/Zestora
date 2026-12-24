package com.ecomerse.merchantmode.dto.productdto;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;

import java.math.BigDecimal;

public record CreateProductRequest(
        @NotNull String productName,
        @NotNull @Positive BigDecimal productPrice,
        @NotNull String description,
        @NotNull @Positive Integer onHand,
        @NotNull @Positive Integer reserve
) {
}
