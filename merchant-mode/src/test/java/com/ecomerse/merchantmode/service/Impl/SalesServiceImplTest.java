package com.ecomerse.merchantmode.service.Impl;

import com.ecomerse.merchantmode.dto.salesdto.CreateSalesRequest;
import com.ecomerse.merchantmode.dto.salesdto.DeleteSalesResponse;
import com.ecomerse.merchantmode.dto.salesdto.SalesResponse;
import com.ecomerse.merchantmode.entity.Merchant;
import com.ecomerse.merchantmode.entity.Sales;
import com.ecomerse.merchantmode.entity.Store;
import com.ecomerse.merchantmode.repository.MerchantRepository;
import com.ecomerse.merchantmode.repository.SalesRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class SalesServiceImplTest {

    @Mock
    private SalesRepository salesRepository;

    @Mock
    private MerchantRepository merchantRepository;

    @InjectMocks
    private SalesServiceImpl salesService;

    private UUID clientId;
    private UUID storeId;
    private Long salesId;

    private Merchant merchant;
    private Store store;
    private Sales sales;

    @BeforeEach
    void setUp() {
        salesService = new SalesServiceImpl(salesRepository, merchantRepository);

        clientId = UUID.randomUUID();
        storeId = UUID.randomUUID();
        salesId = 1L;

        merchant = new Merchant("Test Merchant", "01700000000", "merchant@test.com");
        merchant.setClientId(clientId);

        store = new Store(merchant, "Test Store");
        store.setPublicStoreId(storeId);
        merchant.setStore(store);

        sales = new Sales();
        sales.setStore(store);
    }

    @Test
    @DisplayName("Should create sales with items and calculate totals")
    void createSales_success() {
        when(merchantRepository.findByClientId(clientId)).thenReturn(Optional.of(merchant));

        CreateSalesRequest request = new CreateSalesRequest(null, null, List.of(
                new CreateSalesRequest.SalesItemRequest(UUID.randomUUID(), "Item A", 2, new BigDecimal("100.00")),
                new CreateSalesRequest.SalesItemRequest(UUID.randomUUID(), "Item B", 3, new BigDecimal("200.00"))));

        SalesResponse response = salesService.createSales(clientId, request);

        assertEquals(storeId, response.publicStoreId());
        assertEquals(0, new BigDecimal("300.00").compareTo(response.totalSales()));
        assertEquals(5, response.totalItemSold());
        assertEquals(2, response.items().size());
        verify(salesRepository).save(any(Sales.class));
    }

    @Test
    @DisplayName("Should throw 404 when merchant not found on create")
    void createSales_merchantNotFound_shouldThrow404() {
        when(merchantRepository.findByClientId(clientId)).thenReturn(Optional.empty());

        ResponseStatusException ex = assertThrows(ResponseStatusException.class,
                () -> salesService.createSales(clientId, new CreateSalesRequest(null, null, List.of())));

        assertEquals(HttpStatus.NOT_FOUND, ex.getStatusCode());
        assertTrue(ex.getReason().contains("Merchant not found"));
        verify(salesRepository, never()).save(any());
    }

    @Test
    @DisplayName("Should throw 404 when merchant has no store on create")
    void createSales_noStore_shouldThrow404() {
        merchant.setStore(null);
        when(merchantRepository.findByClientId(clientId)).thenReturn(Optional.of(merchant));

        ResponseStatusException ex = assertThrows(ResponseStatusException.class,
                () -> salesService.createSales(clientId, new CreateSalesRequest(null, null, List.of())));

        assertEquals(HttpStatus.NOT_FOUND, ex.getStatusCode());
        assertTrue(ex.getReason().contains("does not have a store") || ex.getReason().contains("dose not have a store"));
        verify(salesRepository, never()).save(any());
    }

    @Test
    @DisplayName("Should return all sales of the merchant store")
    void getSalesByClientId_success() {
        when(merchantRepository.findByClientId(clientId)).thenReturn(Optional.of(merchant));
        when(salesRepository.findByStorePublicStoreId(storeId)).thenReturn(List.of(sales));

        List<SalesResponse> responses = salesService.getSalesByClientId(clientId);

        assertEquals(1, responses.size());
        assertEquals(storeId, responses.get(0).publicStoreId());
    }

    @Test
    @DisplayName("Should return empty list when store has no sales")
    void getSalesByClientId_noSales_shouldReturnEmptyList() {
        when(merchantRepository.findByClientId(clientId)).thenReturn(Optional.of(merchant));
        when(salesRepository.findByStorePublicStoreId(storeId)).thenReturn(List.of());

        List<SalesResponse> responses = salesService.getSalesByClientId(clientId);

        assertTrue(responses.isEmpty());
    }

    @Test
    @DisplayName("Should throw 404 when merchant not found on get by client id")
    void getSalesByClientId_merchantNotFound_shouldThrow404() {
        when(merchantRepository.findByClientId(clientId)).thenReturn(Optional.empty());

        ResponseStatusException ex = assertThrows(ResponseStatusException.class,
                () -> salesService.getSalesByClientId(clientId));

        assertEquals(HttpStatus.NOT_FOUND, ex.getStatusCode());
        assertTrue(ex.getReason().contains("Merchant not found"));
        verifyNoInteractions(salesRepository);
    }

    @Test
    @DisplayName("Should throw 404 when merchant has no store on get by client id")
    void getSalesByClientId_noStore_shouldThrow404() {
        merchant.setStore(null);
        when(merchantRepository.findByClientId(clientId)).thenReturn(Optional.of(merchant));

        ResponseStatusException ex = assertThrows(ResponseStatusException.class,
                () -> salesService.getSalesByClientId(clientId));

        assertEquals(HttpStatus.NOT_FOUND, ex.getStatusCode());
        verifyNoInteractions(salesRepository);
    }

    @Test
    @DisplayName("Should return sales by id")
    void getSalesById_success() {
        when(salesRepository.findBySalesIdAndStoreMerchantClientId(salesId, clientId)).thenReturn(Optional.of(sales));

        SalesResponse response = salesService.getSalesById(clientId, salesId);

        assertEquals(storeId, response.publicStoreId());
    }

    @Test
    @DisplayName("Should throw 404 when sales not found by id")
    void getSalesById_notFound_shouldThrow404() {
        when(salesRepository.findBySalesIdAndStoreMerchantClientId(salesId, clientId)).thenReturn(Optional.empty());

        ResponseStatusException ex = assertThrows(ResponseStatusException.class,
                () -> salesService.getSalesById(clientId, salesId));

        assertEquals(HttpStatus.NOT_FOUND, ex.getStatusCode());
        assertTrue(ex.getReason().contains("Sales not found"));
    }

    @Test
    @DisplayName("Should update sales items and totals when merchant owns the sale")
    void updateSales_success() {
        when(merchantRepository.findByClientId(clientId)).thenReturn(Optional.of(merchant));
        when(salesRepository.findById(salesId)).thenReturn(Optional.of(sales));

        CreateSalesRequest request = new CreateSalesRequest(null, null, List.of(
                new CreateSalesRequest.SalesItemRequest(UUID.randomUUID(), "Item C", 4, new BigDecimal("80.00"))));

        SalesResponse response = salesService.updateSales(clientId, salesId, request);

        assertEquals(0, new BigDecimal("80.00").compareTo(response.totalSales()));
        assertEquals(4, response.totalItemSold());
        assertEquals(1, response.items().size());
        verify(salesRepository).save(sales);
    }

    @Test
    @DisplayName("Should throw 404 when merchant not found on update")
    void updateSales_merchantNotFound_shouldThrow404() {
        when(merchantRepository.findByClientId(clientId)).thenReturn(Optional.empty());

        ResponseStatusException ex = assertThrows(ResponseStatusException.class,
                () -> salesService.updateSales(clientId, salesId, new CreateSalesRequest(null, null, List.of())));

        assertEquals(HttpStatus.NOT_FOUND, ex.getStatusCode());
        assertTrue(ex.getReason().contains("Merchant not found"));
        verify(salesRepository, never()).save(any());
    }

    @Test
    @DisplayName("Should throw 404 when sales not found on update")
    void updateSales_salesNotFound_shouldThrow404() {
        when(merchantRepository.findByClientId(clientId)).thenReturn(Optional.of(merchant));
        when(salesRepository.findById(salesId)).thenReturn(Optional.empty());

        ResponseStatusException ex = assertThrows(ResponseStatusException.class,
                () -> salesService.updateSales(clientId, salesId, new CreateSalesRequest(null, null, List.of())));

        assertEquals(HttpStatus.NOT_FOUND, ex.getStatusCode());
        assertTrue(ex.getReason().contains("Sales not found"));
        verify(salesRepository, never()).save(any());
    }

    @Test
    @DisplayName("Should throw 403 when merchant does not own the sale on update")
    void updateSales_forbidden_shouldThrow403() {
        Store otherStore = new Store(merchant, "Other Store");
        otherStore.setPublicStoreId(UUID.randomUUID());
        sales.setStore(otherStore);

        when(merchantRepository.findByClientId(clientId)).thenReturn(Optional.of(merchant));
        when(salesRepository.findById(salesId)).thenReturn(Optional.of(sales));

        ResponseStatusException ex = assertThrows(ResponseStatusException.class,
                () -> salesService.updateSales(clientId, salesId, new CreateSalesRequest(null, null, List.of())));

        assertEquals(HttpStatus.FORBIDDEN, ex.getStatusCode());
        assertTrue(ex.getReason().contains("does not own this Sale") || ex.getReason().contains("dose not own this Sale"));
        verify(salesRepository, never()).save(any());
    }

    @Test
    @DisplayName("Should delete sales when merchant owns the sale")
    void deleteSales_success() {
        when(merchantRepository.findByClientId(clientId)).thenReturn(Optional.of(merchant));
        when(salesRepository.findById(salesId)).thenReturn(Optional.of(sales));

        DeleteSalesResponse response = salesService.deleteSales(clientId, salesId);

        assertTrue(response.message().contains("deleted"));
        verify(salesRepository).delete(sales);
    }

    @Test
    @DisplayName("Should throw 404 when merchant not found on delete")
    void deleteSales_merchantNotFound_shouldThrow404() {
        when(merchantRepository.findByClientId(clientId)).thenReturn(Optional.empty());

        ResponseStatusException ex = assertThrows(ResponseStatusException.class,
                () -> salesService.deleteSales(clientId, salesId));

        assertEquals(HttpStatus.NOT_FOUND, ex.getStatusCode());
        assertTrue(ex.getReason().contains("Merchant not found"));
        verify(salesRepository, never()).delete(any());
    }

    @Test
    @DisplayName("Should throw 404 when sales not found on delete")
    void deleteSales_salesNotFound_shouldThrow404() {
        when(merchantRepository.findByClientId(clientId)).thenReturn(Optional.of(merchant));
        when(salesRepository.findById(salesId)).thenReturn(Optional.empty());

        ResponseStatusException ex = assertThrows(ResponseStatusException.class,
                () -> salesService.deleteSales(clientId, salesId));

        assertEquals(HttpStatus.NOT_FOUND, ex.getStatusCode());
        assertTrue(ex.getReason().contains("Sales not found"));
        verify(salesRepository, never()).delete(any());
    }

    @Test
    @DisplayName("Should throw 403 when merchant does not own the sale on delete")
    void deleteSales_forbidden_shouldThrow403() {
        Store otherStore = new Store(merchant, "Other Store");
        otherStore.setPublicStoreId(UUID.randomUUID());
        sales.setStore(otherStore);

        when(merchantRepository.findByClientId(clientId)).thenReturn(Optional.of(merchant));
        when(salesRepository.findById(salesId)).thenReturn(Optional.of(sales));

        ResponseStatusException ex = assertThrows(ResponseStatusException.class,
                () -> salesService.deleteSales(clientId, salesId));

        assertEquals(HttpStatus.FORBIDDEN, ex.getStatusCode());
        assertTrue(ex.getReason().contains("does not own this Sale") || ex.getReason().contains("dose not own this Sale"));
        verify(salesRepository, never()).delete(any());
    }
}