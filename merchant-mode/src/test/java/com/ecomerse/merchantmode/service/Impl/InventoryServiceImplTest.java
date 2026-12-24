package com.ecomerse.merchantmode.service.Impl;

import com.ecomerse.merchantmode.dto.inventorydto.AdjustStockRequest;
import com.ecomerse.merchantmode.dto.inventorydto.DeleteInventoryResponse;
import com.ecomerse.merchantmode.dto.inventorydto.InventoryResponse;
import com.ecomerse.merchantmode.dto.inventorydto.UpdateStockRequest;
import com.ecomerse.merchantmode.entity.Inventory;
import com.ecomerse.merchantmode.entity.Merchant;
import com.ecomerse.merchantmode.entity.Product;
import com.ecomerse.merchantmode.entity.Store;
import com.ecomerse.merchantmode.repository.InventoryRepository;
import com.ecomerse.merchantmode.repository.MerchantRepository;
import com.ecomerse.merchantmode.repository.ProductRepository;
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
import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class InventoryServiceImplTest {

    @Mock
    private InventoryRepository inventoryRepository;

    @Mock
    private ProductRepository productRepository;

    @Mock
    private MerchantRepository merchantRepository;

    @InjectMocks
    private InventoryServiceImpl inventoryService;

    private UUID clientId;
    private UUID productId;

    private Merchant merchant;
    private Store store;
    private Product product;
    private Inventory inventory;

    @BeforeEach
    void setUp() {
        inventoryService = new InventoryServiceImpl(
                inventoryRepository, productRepository, merchantRepository);

        clientId = UUID.randomUUID();
        productId = UUID.randomUUID();

        merchant = new Merchant("Test Merchant", "01700000000", "merchant@test.com");
        merchant.setClientId(clientId);

        store = new Store(merchant, "Test Store");
        merchant.setStore(store);

        product = new Product(store, "Test Product", new BigDecimal("100.00"), "Desc");
        product.setProductId(productId);

        inventory = new Inventory(product, 100);
    }

    @Test
    @DisplayName("Should create inventory when merchant owns the product")
    void createInventory_success() {
        when(merchantRepository.findByClientId(clientId)).thenReturn(Optional.of(merchant));
        when(productRepository.findById(productId)).thenReturn(Optional.of(product));
        when(inventoryRepository.findByProductProductId(productId)).thenReturn(Optional.empty());
        when(inventoryRepository.save(any(Inventory.class))).thenAnswer(inv -> inv.getArgument(0));

        InventoryResponse response = inventoryService.createInventory(
                clientId, productId, "MerchantName", new UpdateStockRequest(50, 0));

        assertEquals(productId, response.productId());
        assertEquals(50, response.onHand());
        verify(inventoryRepository).save(any(Inventory.class));
    }

    @Test
    @DisplayName("Should throw 404 when merchant not found")
    void createInventory_merchantNotFound_shouldThrow404() {
        when(merchantRepository.findByClientId(clientId)).thenReturn(Optional.empty());

        ResponseStatusException ex = assertThrows(ResponseStatusException.class,
                () -> inventoryService.createInventory(
                        clientId, productId, "MerchantName", new UpdateStockRequest(10, 0)));

        assertEquals(HttpStatus.NOT_FOUND, ex.getStatusCode());
        assertTrue(ex.getReason().contains("Merchant not found"));
    }

    @Test
    @DisplayName("Should throw 400 when inventory already exists")
    void createInventory_alreadyExists_shouldThrow400() {
        when(merchantRepository.findByClientId(clientId)).thenReturn(Optional.of(merchant));
        when(productRepository.findById(productId)).thenReturn(Optional.of(product));
        when(inventoryRepository.findByProductProductId(productId)).thenReturn(Optional.of(inventory));

        ResponseStatusException ex = assertThrows(ResponseStatusException.class,
                () -> inventoryService.createInventory(
                        clientId, productId, "MerchantName", new UpdateStockRequest(10, 0)));

        assertEquals(HttpStatus.BAD_REQUEST, ex.getStatusCode());
        assertTrue(ex.getReason().contains("already exists"));
    }

    @Test
    @DisplayName("Should return inventory by product id")
    void getInventoryByProductId_success() {
        when(inventoryRepository.findByProductProductId(productId)).thenReturn(Optional.of(inventory));

        InventoryResponse response = inventoryService.getInventoryByProductId(productId);

        assertEquals(productId, response.productId());
        assertEquals(100, response.onHand());
        assertEquals(0, response.reserved());
    }

    @Test
    @DisplayName("Should throw 404 when inventory not found")
    void getInventoryByProductId_notFound_shouldThrow404() {
        when(inventoryRepository.findByProductProductId(productId)).thenReturn(Optional.empty());

        ResponseStatusException ex = assertThrows(ResponseStatusException.class,
                () -> inventoryService.getInventoryByProductId(productId));

        assertEquals(HttpStatus.NOT_FOUND, ex.getStatusCode());
    }

    @Test
    @DisplayName("Should restock and return updated inventory")
    void updateStock_success() {
        when(merchantRepository.findByClientId(clientId)).thenReturn(Optional.of(merchant));
        when(productRepository.findById(productId)).thenReturn(Optional.of(product));
        when(inventoryRepository.findByProductProductId(productId)).thenReturn(Optional.of(inventory));
        when(inventoryRepository.save(any(Inventory.class))).thenAnswer(inv -> inv.getArgument(0));

        InventoryResponse response = inventoryService.updateStock(
                clientId, productId, "MerchantName", new AdjustStockRequest(-10));

        assertEquals(90, response.onHand());
        assertEquals("MerchantName", response.lastModifiedBy());
        verify(inventoryRepository).save(inventory);
    }

    @Test
    @DisplayName("Should throw 409 when stock would drop below reserved")
    void updateStock_belowReserved_shouldThrow409() {
        inventory.reserve(95);
        when(merchantRepository.findByClientId(clientId)).thenReturn(Optional.of(merchant));
        when(productRepository.findById(productId)).thenReturn(Optional.of(product));
        when(inventoryRepository.findByProductProductId(productId)).thenReturn(Optional.of(inventory));

        ResponseStatusException ex = assertThrows(ResponseStatusException.class,
                () -> inventoryService.updateStock(
                        clientId, productId, "MerchantName", new AdjustStockRequest(-10)));

        assertEquals(HttpStatus.CONFLICT, ex.getStatusCode());
        assertEquals(100, inventory.getOnHand());
        verify(inventoryRepository, never()).save(any());
    }

    @Test
    @DisplayName("Should throw 403 when merchant does not own the product")
    void updateStock_forbidden_shouldThrow403() {
        Store otherStore = new Store(merchant, "Other Store");
        otherStore.setPublicStoreId(UUID.randomUUID());
        product.setStore(otherStore);

        when(merchantRepository.findByClientId(clientId)).thenReturn(Optional.of(merchant));
        when(productRepository.findById(productId)).thenReturn(Optional.of(product));

        ResponseStatusException ex = assertThrows(ResponseStatusException.class,
                () -> inventoryService.updateStock(
                        clientId, productId, "MerchantName", new AdjustStockRequest(10)));

        assertEquals(HttpStatus.FORBIDDEN, ex.getStatusCode());
        assertTrue(ex.getReason().contains("You do not own this product"));
    }

    @Test
    @DisplayName("Should delete inventory when merchant owns the product")
    void deleteInventory_success() {
        when(merchantRepository.findByClientId(clientId)).thenReturn(Optional.of(merchant));
        when(productRepository.findById(productId)).thenReturn(Optional.of(product));
        when(inventoryRepository.findByProductProductId(productId)).thenReturn(Optional.of(inventory));

        DeleteInventoryResponse response = inventoryService.deleteInventory(clientId, productId);

        assertTrue(response.message().contains("Successfully deleted"));
        verify(inventoryRepository).deleteById(inventory.getInventoryId());
    }
}