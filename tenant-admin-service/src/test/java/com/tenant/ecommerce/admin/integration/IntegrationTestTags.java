package com.tenant.ecommerce.admin.integration;

/**
 * 集成测试标签常量。
 *
 * P0 = 阻断级 — 合并前必须通过（TC-001, TC-002, TC-003）
 * P1 = 重要级 — 推荐在合并前通过（TC-004, TC-006）
 * P2 = 常规级 — 迭代内通过即可（TC-005）
 */
public final class IntegrationTestTags {

    private IntegrationTestTags() {}

    /** P0 阻断级: 合并前必须通过 */
    public static final String P0_BLOCKER = "P0-Blocker";

    /** P1 重要级: 推荐合并前通过 */
    public static final String P1_IMPORTANT = "P1-Important";

    /** P2 常规级: 迭代内通过即可 */
    public static final String P2_NICE_TO_HAVE = "P2-NiceToHave";

    /** 需要 MySQL 真实实例/Testcontainers 的测试 */
    public static final String NEEDS_MYSQL = "NeedsMySQL";

    /** 需要 RabbitMQ 真实实例/Testcontainers 的测试 */
    public static final String NEEDS_RABBITMQ = "NeedsRabbitMQ";

    /** 需要 Redis 真实实例/Testcontainers 的测试 */
    public static final String NEEDS_REDIS = "NeedsRedis";

    /** 全链路端到端测试（依赖所有外部服务） */
    public static final String END_TO_END = "EndToEnd";
}
