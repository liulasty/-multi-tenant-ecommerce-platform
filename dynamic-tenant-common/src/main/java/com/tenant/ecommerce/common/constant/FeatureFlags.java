package com.tenant.ecommerce.common.constant;

public final class FeatureFlags {

    public static final String SECKILL = "seckill";
    public static final String ES_SEARCH = "es_search";
    public static final String MQ_ASYNC = "mq_async";

    private FeatureFlags() {
        throw new UnsupportedOperationException("Utility class cannot be instantiated");
    }
}
