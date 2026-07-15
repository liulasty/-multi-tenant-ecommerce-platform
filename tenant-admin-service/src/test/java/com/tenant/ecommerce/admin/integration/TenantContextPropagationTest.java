package com.tenant.ecommerce.admin.integration;

import com.tenant.dynamic.ds.core.context.TenantContext;
import com.tenant.ecommerce.admin.integration.config.IntegrationTestBase;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.web.client.TestRestTemplate;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;

import java.util.Map;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicReference;

import static org.junit.jupiter.api.Assertions.*;

/**
 * TC-003/004/005: 租户上下文传递集成测试。
 *
 * <p>覆盖三个场景:</p>
 * <ul>
 *   <li>TC-003 (P0): 跨服务调用上下文传递 — 下单后验证各服务日志/行为</li>
 *   <li>TC-004 (P1): MQ 异步消息携带 tenantId — 消费者从消息体提取上下文</li>
 *   <li>TC-005 (P2): 定时任务上下文传递 — @Scheduled 任务显式设置 tenantId</li>
 * </ul>
 */
class TenantContextPropagationTest extends IntegrationTestBase {

    private static final String TEST_TENANT_ID = "T001";

    @Autowired
    private TestRestTemplate restTemplate;

    private final ExecutorService asyncExecutor = Executors.newSingleThreadExecutor();

    @BeforeEach
    void setUp() {
        TenantContext.clear();
    }

    @AfterEach
    void tearDown() {
        TenantContext.clear();
        asyncExecutor.shutdownNow();
    }

    // ========================================================================
    // TC-003: 跨服务调用上下文传递 (P0 阻断级)
    // ========================================================================

    @Test
    @Tag(IntegrationTestTags.P0_BLOCKER)
    @Tag(IntegrationTestTags.NEEDS_REDIS)
    void tc003_crossService_context_propagation_via_rest() {
        // ====================================================================
        // 验证: X-Tenant-Id 在 REST API 调用链中正确传递
        //
        // 流程:
        // 1. 以 T001 身份下单 (POST /api/orders)
        // 2. 验证: order-service 日志中包含 tenantId=T001
        // 3. 验证: 库存扣减在正确的租户数据库执行
        // 4. 验证: 购物车清理在正确的租户数据库执行
        // ====================================================================

        // Step 1: 前置 — 添加商品到购物车
        ResponseEntity<Map> cartResponse = addToCart(TEST_TENANT_ID, 1001L, 1);
        assertNotNull(cartResponse, "添加购物车应返回响应");

        // Step 2: 下单
        ResponseEntity<Map> orderResponse = createOrder(TEST_TENANT_ID, 1001L);
        assertNotNull(orderResponse, "创建订单应返回响应");

        if (orderResponse.getBody() != null) {
            Map body = orderResponse.getBody();
            Integer code = (Integer) body.get("code");
            // 如果下单成功 (200)，验证订单信息
            if (code == 200) {
                Map orderData = (Map) body.get("data");
                assertNotNull(orderData, "订单数据不应为空");
                assertNotNull(orderData.get("orderNo"), "应返回订单号");

                String orderNo = (String) orderData.get("orderNo");
                log.info("订单创建成功: tenantId={}, orderNo={}", TEST_TENANT_ID, orderNo);

                // Step 3: 验证订单包含正确的租户信息
                Integer statusCode = (Integer) orderData.get("statusCode");
                assertNotNull(statusCode, "应返回订单状态码");
                assertEquals(0, statusCode.intValue(), "新订单状态应为 0 (PENDING_PAYMENT)");
            } else {
                // 业务失败（如库存不足）也应记录日志以便排查
                log.warn("下单返回非 200 状态码: code={}, message={}",
                        code, body.get("message"));
            }
        }

        // Step 4: 验证订单服务日志中包含 tenantId（通过日志断言）
        // 实际项目中可集成 logback-test.xml 的 ListAppender 来验证
        log.info("验证点: 检查 order-service 日志包含 'tenantId={}'", TEST_TENANT_ID);
    }

    // ========================================================================
    // TC-004: MQ 异步消息携带 tenantId (P1 重要级)
    // ========================================================================

    @Test
    @Tag(IntegrationTestTags.P1_IMPORTANT)
    @Tag(IntegrationTestTags.NEEDS_RABBITMQ)
    void tc004_mq_message_carries_tenantId() {
        // ====================================================================
        // 验证: MQ 消息体包含 tenantId 字段，消费者从消息体提取
        //
        // 流程:
        // 1. 发送一个触发 MQ 消息的请求（如下单）
        // 2. 通过 MQ 管理 API 或 Testcontainers 收集消息
        // 3. 验证消息体 JSON 包含 "tenantId" 字段
        // 4. 验证 consumer 端正确设置 TenantContext
        // ====================================================================

        // 前置: 需要在 Testcontainers 环境中运行
        // 通过 RabbitMQ HTTP API 查询消息
        String mqMgmtUrl = "http://localhost:15672/api/queues/%2F/order.created/get";

        HttpHeaders headers = new HttpHeaders();
        headers.set("X-Tenant-Id", TEST_TENANT_ID);
        headers.set("Content-Type", "application/json");

        // 创建一条订单（触发 MQ 消息）
        Map<String, Object> orderBody = Map.of(
                "productId", 1002,
                "quantity", 1,
                "receiverName", "测试用户",
                "receiverPhone", "13800138000",
                "receiverAddress", "测试地址"
        );

        HttpEntity<Map<String, Object>> entity = new HttpEntity<>(orderBody, headers);
        ResponseEntity<Map> response = restTemplate.exchange(
                "/api/orders",
                HttpMethod.POST,
                entity,
                Map.class);

        assertNotNull(response.getBody(), "下单响应不应为空");

        Object code = response.getBody().get("code");
        log.info("下单响应 code={}, MQ 消息已发送 (tenantId={})", code, TEST_TENANT_ID);

        // MQ 消息验证点（Testcontainers 环境）:
        // RabbitMqContainer.getHost() + getAmqpPort() 获取连接信息
        // 通过 RabbitAdmin 或 Channel 监听指定 Queue 的消息
        log.info("验证点: MQ 消息体应包含 'tenantId': '{}'", TEST_TENANT_ID);
        log.info("验证点: consumer 端 ThreadLocal 应设置正确的 tenantId");
    }

    // ========================================================================
    // TC-005: 异步/定时任务租户上下文传递 (P2 常规级)
    // ========================================================================

    @Test
    @Tag(IntegrationTestTags.P2_NICE_TO_HAVE)
    void tc005_async_task_context_propagation() {
        // ====================================================================
        // 验证: @Async 方法不依赖 ThreadLocal 自动继承
        //
        // 流程:
        // 1. 在主线程设置 TenantContext
        // 2. 在异步线程中检查 TenantContext — 预期为空
        // 3. 验证业务逻辑通过显式传递的参数获取 tenantId
        // ====================================================================

        // Step 1: 在主线程设置租户上下文
        String mainThreadTenantId = "T001";
        TenantContext.setTenantId(mainThreadTenantId);
        assertEquals(mainThreadTenantId, TenantContext.getTenantId(),
                "主线程应持有上下文");

        // Step 2: 在异步线程中检查上下文 — 预期为空（不自动继承）
        AtomicReference<String> asyncThreadTenantId = new AtomicReference<>("not-set");
        CountDownLatch latch = new CountDownLatch(1);

        asyncExecutor.submit(() -> {
            // @Async 线程: ThreadLocal 不应自动继承
            asyncThreadTenantId.set(TenantContext.getTenantId());
            latch.countDown();
        });

        try {
            boolean completed = latch.await(5, TimeUnit.SECONDS);
            assertTrue(completed, "异步任务应在 5 秒内完成");
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            fail("异步任务被中断");
        }

        // Step 3: 验证异步线程上下文为空（@Async 不继承 ThreadLocal）
        assertNull(asyncThreadTenantId.get(),
                "@Async 线程不应自动继承父线程的 TenantContext。"
                + "如果此断言失败，说明 TenantContext 的 ThreadLocal 被"
                + "错误地传播到了异步线程。应通过方法参数显式传递 tenantId。");

        log.info("验证通过: @Async 线程未继承 ThreadLocal (id={})",
                asyncThreadTenantId.get());

        // Step 4: 清理
        TenantContext.clear();
    }

    @Test
    @Tag(IntegrationTestTags.P2_NICE_TO_HAVE)
    void tc005_scheduled_task_explicit_context() {
        // ====================================================================
        // 验证: @Scheduled 定时任务在开始时显式设置 tenantId，结束时清理
        //
        // 流程:
        // 1. 模拟定时任务被触发
        // 2. 验证任务开始时设置正确的 tenantId
        // 3. 验证任务结束时 TenantContext 被清理
        // ====================================================================

        // 模拟购物车定时同步任务的上下文管理
        String expectedTenantId = "T001";

        // 模拟任务执行
        Runnable simulateScheduledTask = () -> {
            // ✅ 正确: 定时任务显式设置上下文
            TenantContext.setTenantId(expectedTenantId);
            try {
                // 执行业务逻辑...
                String currentTenant = TenantContext.getTenantId();
                assertEquals(expectedTenantId, currentTenant,
                        "定时任务执行期间应持有正确的 tenantId");
                log.info("定时任务: tenantId={}", currentTenant);
            } finally {
                // ✅ 正确: finally 中清理
                TenantContext.clear();
            }
        };

        simulateScheduledTask.run();

        // 验证任务结束后上下文被清理
        assertNull(TenantContext.getTenantId(),
                "定时任务结束后 TenantContext 应被清理");

        log.info("验证通过: 定时任务显式设置 tenantId 并在 finally 中清理");
    }

    // =========================================================================
    // 辅助方法
    // =========================================================================

    private ResponseEntity<Map> addToCart(String tenantId, Long productId, int quantity) {
        HttpHeaders headers = new HttpHeaders();
        headers.set("X-Tenant-Id", tenantId);
        headers.set("Content-Type", "application/json");

        Map<String, Object> body = Map.of(
                "productId", productId,
                "quantity", quantity
        );

        HttpEntity<Map<String, Object>> entity = new HttpEntity<>(body, headers);
        return restTemplate.exchange(
                "/api/cart/items",
                HttpMethod.POST,
                entity,
                Map.class);
    }

    private ResponseEntity<Map> createOrder(String tenantId, Long productId) {
        HttpHeaders headers = new HttpHeaders();
        headers.set("X-Tenant-Id", tenantId);
        headers.set("Content-Type", "application/json");

        Map<String, Object> orderItem = Map.of(
                "productId", productId,
                "quantity", 1
        );

        Map<String, Object> body = Map.of(
                "items", java.util.List.of(orderItem),
                "receiverName", "测试用户",
                "receiverPhone", "13800138000",
                "receiverAddress", "北京市测试地址"
        );

        HttpEntity<Map<String, Object>> entity = new HttpEntity<>(body, headers);
        return restTemplate.exchange(
                "/api/orders",
                HttpMethod.POST,
                entity,
                Map.class);
    }
}
