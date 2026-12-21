package com.ecomerse.merchantmode.service.Impl;

import com.ecomerse.merchantmode.dto.productdto.CreateProductRequest;
import com.ecomerse.merchantmode.dto.productdto.DeleteProductResponse;
import com.ecomerse.merchantmode.dto.productdto.ProductResponse;
import com.ecomerse.merchantmode.dto.productdto.UpdateProductRequest;
import com.ecomerse.merchantmode.entity.Inventory;
import com.ecomerse.merchantmode.entity.Merchant;
import com.ecomerse.merchantmode.entity.Product;
import com.ecomerse.merchantmode.entity.Store;
import com.ecomerse.merchantmode.repository.InventoryRepository;
import com.ecomerse.merchantmode.repository.MerchantRepository;
import com.ecomerse.merchantmode.repository.ProductRepository;
import com.ecomerse.merchantmode.status.ProductStatus;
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
class ProductServiceImplTest {

    @Mock
    private MerchantRepository merchantRepository;

    @Mock
    private ProductRepository productRepository;

    @Mock
    private InventoryRepository inventoryRepository;

    @InjectMocks
    private ProductServiceImpl productService;

    private UUID clientId;
    private UUID productId;

    private Merchant merchant;
    private Store store;
    private Product product;

    @BeforeEach
    void setUp() {
        productService = new ProductServiceImpl(merchantRepository, productRepository, inventoryRepository);

        clientId = UUID.randomUUID();
        productId = UUID.randomUUID();

        merchant = new Merchant("Test Merchant", "01700000000", "merchant@test.com");
        merchant.setClientId(clientId);

        store = new Store(merchant, "Test Store");
        merchant.setStore(store);

        product = new Product(store, "Test Product", new BigDecimal("100.00"), "Desc");
        product.setProductId(productId);
    }

    @Test
    @DisplayName("Should create product and inventory successfully")
    void createProduct_success() {
        when(merchantRepository.findByClientId(clientId)).thenReturn(Optional.of(merchant));
        when(productRepository.save(any(Product.class))).thenAnswer(inv -> inv.getArgument(0));
        when(inventoryRepository.save(any(Inventory.class))).thenAnswer(inv -> inv.getArgument(0));

        CreateProductRequest request = new CreateProductRequest(
                "Cow Milk", new BigDecimal("55.00"), "Fresh", 20, 5);

        ProductResponse response = productService.createProduct(clientId, "MerchantName", request);

        assertNotNull(response);
        assertEquals("Cow Milk", response.productName());
        assertEquals(new BigDecimal("55.00"), response.productPrice());
        assertEquals(ProductStatus.ACTIVE, response.status());
        assertEquals("MerchantName", response.lastModifiedBy());
        verify(productRepository).save(any(Product.class));
        verify(inventoryRepository).save(any(Inventory.class));
    }

    @Test
    @DisplayName("Should throw 404 when merchant not found")
    void createProduct_merchantNotFound_shouldThrow404() {
        when(merchantRepository.findByClientId(clientId)).thenReturn(Optional.empty());

        ResponseStatusException ex = assertThrows(ResponseStatusException.class,
                () -> productService.createProduct(clientId, "MerchantName",
                        new CreateProductRequest("A", BigDecimal.TEN, "d", 1, 0)));

        assertEquals(HttpStatus.NOT_FOUND, ex.getStatusCode());
        assertTrue(ex.getReason().contains("Merchant not found"));
    }

    @Test
    @DisplayName("Should throw 404 when merchant has no store")
    void createProduct_noStore_shouldThrow404() {
        merchant.setStore(null);
        when(merchantRepository.findByClientId(clientId)).thenReturn(Optional.of(merchant));

        ResponseStatusException ex = assertThrows(ResponseStatusException.class,
                () -> productService.createProduct(clientId, "MerchantName",
                        new CreateProductRequest("A", BigDecimal.TEN, "d", 1, 0)));

        assertEquals(HttpStatus.NOT_FOUND, ex.getStatusCode());
        assertTrue(ex.getReason().contains("active store"));
    }

    @Test
    @DisplayName("Should return product by id")
    void getProductById_success() {
        when(productRepository.findById(productId)).thenReturn(Optional.of(product));

        ProductResponse response = productService.getProductById(productId);

        assertEquals(productId, response.productId());
        assertEquals("Test Product", response.productName());
    }

    @Test
    @DisplayName("Should throw 404 when product not found")
    void getProductById_notFound_shouldThrow404() {
        when(productRepository.findById(productId)).thenReturn(Optional.empty());

        ResponseStatusException ex = assertThrows(ResponseStatusException.class,
                () -> productService.getProductById(productId));

        assertEquals(HttpStatus.NOT_FOUND, ex.getStatusCode());
    }

    @Test
    @DisplayName("Should update product fields")
    void updateProduct_success() {
        when(merchantRepository.findByClientId(clientId)).thenReturn(Optional.of(merchant));
        when(productRepository.findById(productId)).thenReturn(Optional.of(product));
        when(productRepository.save(any(Product.class))).thenAnswer(inv -> inv.getArgument(0));

        UpdateProductRequest request = new UpdateProductRequest(
                "Updated Name", new BigDecimal("120.00"), "New desc", ProductStatus.INACTIVE);

        ProductResponse response = productService.updateProduct(
                clientId, productId, "MerchantName", request);

        assertEquals("Updated Name", response.productName());
        assertEquals(new BigDecimal("120.00"), response.productPrice());
        assertEquals(ProductStatus.INACTIVE, response.status());
        assertEquals("MerchantName", response.lastModifiedBy());
        verify(productRepository).save(product);
    }

    @Test
    @DisplayName("Should delete product when merchant owns it")
    void deleteProduct_success() {
        when(merchantRepository.findByClientId(clientId)).thenReturn(Optional.of(merchant));
        when(productRepository.findById(productId)).thenReturn(Optional.of(product));

        DeleteProductResponse response = productService.deleteProduct(clientId, productId);

        assertTrue(response.message().contains("deleted"));
        verify(productRepository).delete(product);
    }

    @Test
    @DisplayName("Should throw 403 when merchant does not own product")
    void deleteProduct_forbidden_shouldThrow403() {
        Store otherStore = new Store(merchant, "Other Store");
        otherStore.setPublicStoreId(UUID.randomUUID());
        product.setStore(otherStore);

        when(merchantRepository.findByClientId(clientId)).thenReturn(Optional.of(merchant));
        when(productRepository.findById(productId)).thenReturn(Optional.of(product));

        ResponseStatusException ex = assertThrows(ResponseStatusException.class,
                () -> productService.deleteProduct(clientId, productId));

        assertEquals(HttpStatus.FORBIDDEN, ex.getStatusCode());
        verify(productRepository, never()).delete(any());
    }
}