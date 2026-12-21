package com.ecomerse.merchantmode.entity;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.time.Instant;

import static org.junit.jupiter.api.Assertions.*;

@ExtendWith(MockitoExtension.class)
class SalesTest {

    @Mock
    private Store store;

    @Test
    @DisplayName("setTotalSales should accept non-negative values")
    void setTotalSales_shouldAcceptNonNegative() {
        Sales sales = new Sales();

        sales.setTotalSales(new BigDecimal("150.50"));

        assertEquals(new BigDecimal("150.50"), sales.getTotalSales());
    }

    @Test
    @DisplayName("setTotalSales should throw exception when negative")
    void setTotalSales_whenNegative_shouldThrow() {
        Sales sales = new Sales();

        assertThrows(IllegalArgumentException.class,
                () -> sales.setTotalSales(new BigDecimal("-1")));
    }

    @Test
    @DisplayName("setTotalItemSold should accept non-negative values")
    void setTotalItemSold_shouldAcceptNonNegative() {
        Sales sales = new Sales();

        sales.setTotalItemSold(10);

        assertEquals(10, sales.getTotalItemSold());
    }

    @Test
    @DisplayName("setTotalItemSold should throw when negative")
    void setTotalItemSold_whenNegative_shouldThrow() {
        Sales sales = new Sales();

        assertThrows(IllegalArgumentException.class, () -> sales.setTotalItemSold(-1));
    }

    @Test
    @DisplayName("should add the item to the list and set the sales reference on the item")
    void addSalesItem_shouldAddItemAndSetBackReference() {
        Sales sales = new Sales(store, BigDecimal.ZERO, 0,
                Instant.now().minusSeconds(3600), Instant.now());
        SalesItem item = new SalesItem();

        sales.addSalesItem(item);

        assertEquals(1, sales.getSalesItems().size());
        assertSame(item, sales.getSalesItems().get(0));
        assertSame(sales, item.getSales());
    }

    @Test
    @DisplayName("should remove the item and clear the sales reference")
    void removeSalesItem_shouldRemoveItemAndClearBackReference() {
        Sales sales = new Sales(store, BigDecimal.ZERO, 0,
                Instant.now().minusSeconds(3600), Instant.now());
        SalesItem item = new SalesItem();
        sales.addSalesItem(item);

        sales.removeSalesItem(item);

        assertTrue(sales.getSalesItems().isEmpty());
        assertNull(item.getSales());
    }
}