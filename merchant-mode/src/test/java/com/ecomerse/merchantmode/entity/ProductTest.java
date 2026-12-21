package com.ecomerse.merchantmode.entity;

import com.ecomerse.merchantmode.status.ProductStatus;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;

import static org.junit.jupiter.api.Assertions.*;

@ExtendWith(MockitoExtension.class)
class ProductTest {

    @Mock
    private Store store;

    @Test
    @DisplayName("constructor should set ACTIVE status and defaults")
    void constructor_shouldSetActiveStatusAndDefaults() {
        Product product = new Product(store, "Cow Milk", new BigDecimal("55.00"), "Fresh milk");

        assertNotNull(product.getProductId());
        assertEquals(store, product.getStore());
        assertEquals("Cow Milk", product.getProductName());
        assertEquals(new BigDecimal("55.00"), product.getProductPrice());
        assertEquals("Fresh milk", product.getDescription());
        assertEquals(ProductStatus.ACTIVE, product.getStatus());
        assertEquals("merchant-mode", product.getLastModifiedBy());
        assertEquals(1, product.getRaw_version());
    }

    @Test
    @DisplayName("setStatus should update status")
    void setStatus_shouldUpdateStatus() {
        Product product = new Product(store, "Cow Milk", new BigDecimal("55.00"), "Fresh milk");

        product.setStatus(ProductStatus.INACTIVE);

        assertEquals(ProductStatus.INACTIVE, product.getStatus());
    }
}