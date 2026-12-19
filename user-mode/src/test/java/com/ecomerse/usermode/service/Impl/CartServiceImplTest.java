package com.ecomerse.usermode.service.Impl;

import com.ecomerse.usermode.dto.cartdto.AddItemToCartResponse;
import com.ecomerse.usermode.entity.Cart;
import com.ecomerse.usermode.entity.CartItem;
import com.ecomerse.usermode.entity.Product;
import com.ecomerse.usermode.entity.UserAccount;
import com.ecomerse.usermode.repository.AccountRepository;
import com.ecomerse.usermode.repository.CartRepository;
import com.ecomerse.usermode.repository.ProductRepository;
import com.ecomerse.usermode.status.CartStatus;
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
import java.util.ArrayList;
import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class CartServiceImplTest {

    @Mock
    private CartRepository cartRepository;

    @Mock
    private AccountRepository accountRepository;

    @Mock
    private ProductRepository productRepository;

    @InjectMocks
    private CartServiceImpl cartService;

    private UUID clientId;
    private UUID userId;
    private UUID productId;

    private UserAccount userAccount;
    private Cart cart;
    private Product product;

    @BeforeEach
    void setUp() {

        cartService = new CartServiceImpl(cartRepository, productRepository, accountRepository);

        clientId = UUID.randomUUID();
        userId = UUID.randomUUID();
        productId = UUID.randomUUID();

        userAccount = new UserAccount(clientId, "Test User", "test@example.com", "01700000000");
        userAccount.setClientId(clientId);
        userAccount.setUserId(userId);

        cart = new Cart();
        cart.setCartId(100L);
        cart.setCartItems(new ArrayList<>());
        cart.setTotalValue(BigDecimal.ZERO);

        product = new Product();
        product.setProductId(productId);
        product.setProductName("Test Product");
        product.setProductPrice(new BigDecimal("100.00"));
    }

    @Test
    @DisplayName("Should add a new item when product is not already in the cart")
    void addItemToCart_newItem_success() {
        when(accountRepository.findByClientId(clientId)).thenReturn(Optional.of(userAccount));
        when(cartRepository.findByUserIdAndStatus(userId, CartStatus.ACTIVE)).thenReturn(Optional.of(cart));
        when(productRepository.findById(productId)).thenReturn(Optional.of(product));
        when(cartRepository.save(any(Cart.class))).thenAnswer(inv -> inv.getArgument(0));


        AddItemToCartResponse response = cartService.addItemToCart(clientId, productId, 3);

        assertNotNull(response);
        assertEquals(1, cart.getCartItems().size());

        CartItem cartItem = cart.getCartItems().get(0);

        assertEquals(product,  cartItem.getProduct());
        assertEquals(3, cartItem.getQuantity());
        assertEquals(cart, cartItem.getCart());
        assertEquals(new BigDecimal("300.00"), cart.getTotalValue());
        verify(cartRepository).save(cart);
    }

    @Test
    @DisplayName("Should Increase the Quantity of existing Item in the cart")
    void addItemToCart_existingItem_shouldIncreaseQuantity() {
        CartItem existingItem = new CartItem(cart, product, 3);
        cart.getCartItems().add(existingItem);

        when(accountRepository.findByClientId(clientId)).thenReturn(Optional.of(userAccount));
        when(cartRepository.findByUserIdAndStatus(userId, CartStatus.ACTIVE)).thenReturn(Optional.of(cart));
        when(productRepository.findById(productId)).thenReturn(Optional.of(product));
        when(cartRepository.save(any(Cart.class))).thenAnswer(inv -> inv.getArgument(0));

        cartService.addItemToCart(clientId, productId, 3);

        assertEquals(1, cart.getCartItems().size());
        assertEquals(6, existingItem.getQuantity());
        assertEquals(new BigDecimal("600.00"), cart.getTotalValue());


        verify(cartRepository).save(cart);
    }

    @Test
    @DisplayName("Should Throw 404 when cart is not found")
    void addItemToCart_noCart_shouldThrow404Exception() {
        when(accountRepository.findByClientId(clientId)).thenReturn(Optional.of(userAccount));
        when(cartRepository.findByUserIdAndStatus(userId, CartStatus.ACTIVE)).thenReturn(Optional.empty());

        ResponseStatusException exception = assertThrows(ResponseStatusException.class,
                () -> cartService.addItemToCart(clientId, productId, 3));

        assertEquals(HttpStatus.NOT_FOUND, exception.getStatusCode());
        assertTrue(exception.getReason().contains("Cart not found"));
    }

    @Test
    @DisplayName("Should Throw 404 when product is not found")
    void addItemToCart_noProduct_shouldThrow404Exception() {
        when(accountRepository.findByClientId(clientId)).thenReturn(Optional.of(userAccount));
        when(cartRepository.findByUserIdAndStatus(userId, CartStatus.ACTIVE)).thenReturn(Optional.of(cart));
        when(productRepository.findById(productId)).thenReturn(Optional.empty());

        ResponseStatusException exception = assertThrows(ResponseStatusException.class,
                () -> cartService.addItemToCart(clientId, productId, 3));

        assertEquals(HttpStatus.NOT_FOUND, exception.getStatusCode());
        assertTrue(exception.getReason().contains("Product not found"));
    }

    @Test
    @DisplayName("Should completely remove an Item from cart if remove quantity >= existing quantity")
    void removeItemFromCart_removeItemCompletely_success() {
        CartItem cartItem = new CartItem(cart, product, 3);
        cart.getCartItems().add(cartItem);

        when(accountRepository.findByClientId(clientId)).thenReturn(Optional.of(userAccount));
        when(cartRepository.findByUserIdAndStatus(userAccount.getUserId(), CartStatus.ACTIVE)).thenReturn(Optional.of(cart));
        when(cartRepository.save(any(Cart.class))).thenAnswer(inv -> inv.getArgument(0));

        cartService.removeItemFromCart(clientId, productId, 5);

        assertTrue(cart.getCartItems().isEmpty());
        assertNull(cartItem.getCart());
        assertEquals(BigDecimal.ZERO, cart.getTotalValue());
        verify(cartRepository).save(cart);
    }

    @Test
    void removeItemFromCart_removeExistingItemPartially_decreaseQuantity_success() {
        CartItem cartItem = new CartItem(cart, product, 10);
        cart.getCartItems().add(cartItem);
        cart.recalculateTotalValue();

        when(accountRepository.findByClientId(clientId)).thenReturn(Optional.of(userAccount));
        when(cartRepository.findByUserIdAndStatus(userId, CartStatus.ACTIVE)).thenReturn(Optional.of(cart));
        when(cartRepository.save(any(Cart.class))).thenAnswer(inv -> inv.getArgument(0));

        assertEquals(new BigDecimal("1000.00"), cart.getTotalValue());

        cartService.removeItemFromCart(clientId, productId, 4);

        assertEquals(1, cart.getCartItems().size());
        assertEquals(6, cart.getCartItems().get(0).getQuantity());
        assertEquals(new BigDecimal("600.00"), cart.getTotalValue());
        verify(cartRepository).save(cart);
    }

    @Test
    void removeItemFromCart_itemNotFound(){
        when(accountRepository.findByClientId(clientId)).thenReturn(Optional.of(userAccount));
        when(cartRepository.findByUserIdAndStatus(userId, CartStatus.ACTIVE)).thenReturn(Optional.of(cart));

        ResponseStatusException exception = assertThrows(ResponseStatusException.class,
                () -> cartService.removeItemFromCart(clientId, productId, 5));

        assertEquals(HttpStatus.NOT_FOUND, exception.getStatusCode());
        assertTrue(exception.getReason().equals("Item not found in the cart"));
    }

    @Test
    void clearCart() {
        CartItem cartItem = new CartItem(cart, product, 3);
        cart.getCartItems().add(cartItem);
        cart.recalculateTotalValue();

        when(accountRepository.findByClientId(clientId)).thenReturn(Optional.of(userAccount));
        when(cartRepository.findByUserIdAndStatus(userId, CartStatus.ACTIVE)).thenReturn(Optional.of(cart));
        when(cartRepository.save(any(Cart.class))).thenAnswer(inv -> inv.getArgument(0));

        cartService.clearCart(clientId);

        assertTrue(cart.getCartItems().isEmpty());
        assertEquals(cart.getCartItems().size(), 0);
        assertEquals(BigDecimal.ZERO, cart.getTotalValue());
        verify(cartRepository).save(cart);
    }
}