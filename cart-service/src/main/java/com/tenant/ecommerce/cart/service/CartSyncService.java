package com.tenant.ecommerce.cart.service;

public interface CartSyncService {

    void syncCartToDb();

    void syncUserCartToDb(Long userId);

    void cleanupExpiredCarts();
}
