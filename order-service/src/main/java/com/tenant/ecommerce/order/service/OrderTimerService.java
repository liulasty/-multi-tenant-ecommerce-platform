package com.tenant.ecommerce.order.service;

public interface OrderTimerService {

    /**
     * Automatically cancel expired orders that are still PENDING_PAYMENT
     * beyond the configured timeout. Runs every minute.
     */
    void autoCancelExpiredOrders();

    /**
     * Check and cancel a specific order, releasing its stock.
     */
    void checkAndCancelOrder(String orderNo);
}
