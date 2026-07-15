package com.tenant.ecommerce.cart.controller;

import com.tenant.ecommerce.cart.dto.CartAddRequest;
import com.tenant.ecommerce.cart.dto.CartItemVO;
import com.tenant.ecommerce.cart.dto.CartSummaryVO;
import com.tenant.ecommerce.cart.dto.CartUpdateRequest;
import com.tenant.ecommerce.cart.service.CartService;
import com.tenant.ecommerce.common.api.Result;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/cart")
@RequiredArgsConstructor
public class CartController {

    private final CartService cartService;

    @PostMapping("/items")
    public Result<CartItemVO> addToCart(@Valid @RequestBody CartAddRequest request) {
        CartItemVO cartItem = cartService.addToCart(request);
        return Result.success(cartItem);
    }

    @DeleteMapping("/items/{productId}")
    public Result<Void> removeFromCart(@PathVariable Long productId) {
        cartService.removeFromCart(productId);
        return Result.success();
    }

    @PutMapping("/items/{productId}")
    public Result<CartItemVO> updateQuantity(@PathVariable Long productId,
                                              @Valid @RequestBody CartUpdateRequest request) {
        CartItemVO cartItem = cartService.updateQuantity(productId, request);
        return Result.success(cartItem);
    }

    @GetMapping("/items")
    public Result<List<CartItemVO>> getCartItems() {
        List<CartItemVO> items = cartService.getCartItems();
        return Result.success(items);
    }

    @GetMapping("/summary")
    public Result<CartSummaryVO> getCartSummary() {
        CartSummaryVO summary = cartService.getCartSummary();
        return Result.success(summary);
    }

    @PutMapping("/items/{productId}/select")
    public Result<CartItemVO> toggleSelect(@PathVariable Long productId,
                                            @RequestParam(defaultValue = "true") boolean selected) {
        CartItemVO cartItem = cartService.toggleSelect(productId, selected);
        return Result.success(cartItem);
    }

    @PutMapping("/select-all")
    public Result<Void> selectAll(@RequestParam(defaultValue = "true") boolean selected) {
        cartService.selectAll(selected);
        return Result.success();
    }

    @GetMapping("/items/selected")
    public Result<List<CartItemVO>> getSelectedItems() {
        List<CartItemVO> items = cartService.getSelectedItems();
        return Result.success(items);
    }

    @DeleteMapping("/clear")
    public Result<Void> clearCart() {
        cartService.clearCart();
        return Result.success();
    }
}
