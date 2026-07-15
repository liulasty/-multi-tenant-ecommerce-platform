package com.tenant.ecommerce.order.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.tenant.ecommerce.order.entity.Order;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.util.List;
import java.util.Set;

@Mapper
public interface OrderMapper extends BaseMapper<Order> {

    Order findByOrderNo(@Param("orderNo") String orderNo);

    List<Order> findRecentOrders(@Param("limit") int limit);

    List<Order> findByOrderNos(@Param("orderNos") Set<String> orderNos);

    List<Order> findPendingPaymentOrdersOlderThan(@Param("timeoutMinutes") int timeoutMinutes);

    /**
     * Lock stock: decrement available_stock, increment locked_stock.
     * Only updates if sufficient stock exists.
     * Returns number of rows affected (0 if insufficient stock).
     */
    int updateStockLock(@Param("productId") Long productId, @Param("quantity") Integer quantity);

    /**
     * Release stock: increment available_stock, decrement locked_stock.
     * Used when order is cancelled.
     */
    int updateStockRelease(@Param("productId") Long productId, @Param("quantity") Integer quantity);
}
