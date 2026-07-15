package com.tenant.ecommerce.order.controller;

import com.tenant.ecommerce.common.api.PageResponse;
import com.tenant.ecommerce.common.api.Result;
import com.tenant.ecommerce.order.dto.OrderCreateRequest;
import com.tenant.ecommerce.order.dto.OrderPageRequest;
import com.tenant.ecommerce.order.dto.OrderStatusUpdateRequest;
import com.tenant.ecommerce.order.dto.OrderVO;
import com.tenant.ecommerce.order.service.OrderService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/orders")
@RequiredArgsConstructor
public class OrderController {

    private final OrderService orderService;

    @PostMapping
    public Result<OrderVO> createOrder(@Valid @RequestBody OrderCreateRequest request) {
        OrderVO order = orderService.createOrder(request);
        return Result.success(order);
    }

    @GetMapping("/{id}")
    public Result<OrderVO> getOrderById(@PathVariable Long id) {
        OrderVO order = orderService.getOrderById(id);
        return Result.success(order);
    }

    @GetMapping("/no/{orderNo}")
    public Result<OrderVO> getOrderByOrderNo(@PathVariable String orderNo) {
        // Convert domain entity to VO for the API response
        com.tenant.ecommerce.order.entity.Order order = orderService.getOrderByOrderNo(orderNo);
        OrderVO vo = convertEntityToVO(order);
        return Result.success(vo);
    }

    @GetMapping("/page")
    public Result<PageResponse<OrderVO>> getUserOrders(@Valid OrderPageRequest request) {
        PageResponse<OrderVO> page = orderService.getUserOrders(request);
        return Result.success(page);
    }

    @PutMapping("/{orderNo}/status")
    public Result<OrderVO> updateOrderStatus(@PathVariable String orderNo,
                                              @Valid @RequestBody OrderStatusUpdateRequest request) {
        request.setOrderNo(orderNo);
        OrderVO order = orderService.updateOrderStatus(request);
        return Result.success(order);
    }

    @PostMapping("/{orderNo}/cancel")
    public Result<OrderVO> cancelOrder(@PathVariable String orderNo) {
        OrderVO order = orderService.cancelOrder(orderNo);
        return Result.success(order);
    }

    @PostMapping("/{orderNo}/pay")
    public Result<OrderVO> processPayment(@PathVariable String orderNo) {
        OrderVO order = orderService.processPayment(orderNo);
        return Result.success(order);
    }

    @GetMapping("/recent")
    public Result<PageResponse<OrderVO>> getRecentOrders(
            @RequestParam Long userId,
            @RequestParam(defaultValue = "1") int page,
            @RequestParam(defaultValue = "10") int size) {
        PageResponse<OrderVO> result = orderService.getRecentOrders(userId, page, size);
        return Result.success(result);
    }

    private OrderVO convertEntityToVO(com.tenant.ecommerce.order.entity.Order order) {
        // This is a simple adapter; items are loaded via the service
        return OrderVO.builder()
                .id(order.getId())
                .orderNo(order.getOrderNo())
                .userId(order.getUserId())
                .totalAmount(order.getTotalAmount())
                .statusCode(order.getStatus())
                .statusDesc(com.tenant.ecommerce.common.constant.OrderStatus.fromCode(order.getStatus()).name())
                .receiverName(order.getReceiverName())
                .receiverPhone(order.getReceiverPhone())
                .receiverAddress(order.getReceiverAddress())
                .remark(order.getRemark())
                .paymentTime(order.getPaymentTime())
                .shipTime(order.getShipTime())
                .completeTime(order.getCompleteTime())
                .cancelTime(order.getCancelTime())
                .createTime(order.getCreateTime())
                .updateTime(order.getUpdateTime())
                .build();
    }
}
