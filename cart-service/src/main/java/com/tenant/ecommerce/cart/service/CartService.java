package com.tenant.ecommerce.cart.service;

import com.tenant.ecommerce.cart.dto.CartAddRequest;
import com.tenant.ecommerce.cart.dto.CartItemVO;
import com.tenant.ecommerce.cart.dto.CartSummaryVO;
import com.tenant.ecommerce.cart.dto.CartUpdateRequest;

import java.util.List;

public interface CartService {

    CartItemVO addToCart(CartAddRequest request);

    void removeFromCart(Long productId);

    CartItemVO updateQuantity(Long productId, CartUpdateRequest request);

    List<CartItemVO> getCartItems();

    CartSummaryVO getCartSummary();

    CartItemVO toggleSelect(Long productId, boolean selected);

    void selectAll(boolean selected);

    List<CartItemVO> getSelectedItems();

    void clearCart();
}
