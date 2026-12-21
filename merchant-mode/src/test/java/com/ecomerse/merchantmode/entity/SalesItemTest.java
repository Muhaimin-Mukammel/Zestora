package com.ecomerse.merchantmode.entity;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mockito.Mock;

import java.math.BigDecimal;

import static org.junit.jupiter.api.Assertions.*;

class SalesItemTest {

    @Mock
    private Sales sales;

    @Test
    @DisplayName("setQuantitySold should accept non-negative values")
    void setQuantitySold_shouldAcceptNonNegative() {
        SalesItem item = new SalesItem(sales, "Product A", 2, new BigDecimal("20.00"));

        item.setQuantitySold(5);

        assertEquals(5, item.getQuantitySold());
    }

    @Test
    @DisplayName("setQuantitySold should throw when negative")
    void setQuantitySold_whenNegative_shouldThrow() {
        SalesItem item = new SalesItem(sales, "Product A", 2, new BigDecimal("20.00"));

        assertThrows(IllegalArgumentException.class, () -> item.setQuantitySold(-1));
    }

    @Test
    @DisplayName("setTotalPrice should accept non-negative values")
    void setTotalPrice_shouldAcceptNonNegative() {
        SalesItem item = new SalesItem(sales, "Product A", 2, new BigDecimal("20.00"));

        item.setTotalPrice(new BigDecimal("99.99"));

        assertEquals(new BigDecimal("99.99"), item.getTotalPrice());
    }

    @Test
    @DisplayName("setTotalPrice should throw when negative")
    void setTotalPrice_whenNegative_shouldThrow() {
        SalesItem item = new SalesItem(sales, "Product A", 2, new BigDecimal("20.00"));

        assertThrows(IllegalArgumentException.class,
                () -> item.setTotalPrice(new BigDecimal("-0.01")));
    }
}