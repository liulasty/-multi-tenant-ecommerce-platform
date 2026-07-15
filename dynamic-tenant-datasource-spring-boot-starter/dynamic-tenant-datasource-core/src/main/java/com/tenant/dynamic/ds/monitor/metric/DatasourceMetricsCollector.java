package com.tenant.dynamic.ds.monitor.metric;

import com.tenant.dynamic.ds.core.router.DynamicDataSource;
import com.zaxxer.hikari.HikariDataSource;
import io.micrometer.core.instrument.Gauge;
import io.micrometer.core.instrument.MeterRegistry;
import io.micrometer.core.instrument.Timer;
import jakarta.annotation.PostConstruct;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import javax.sql.DataSource;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicLong;

public class DatasourceMetricsCollector {

    private static final Logger log = LoggerFactory.getLogger(DatasourceMetricsCollector.class);
    private static final String PREFIX = "tenant.datasource";

    private final DynamicDataSource dynamicDataSource;
    private final MeterRegistry meterRegistry;
    private final AtomicLong switchCount = new AtomicLong(0);
    private final AtomicLong switchFailureCount = new AtomicLong(0);
    private final Map<String, Timer> tenantTimers = new ConcurrentHashMap<>();

    public DatasourceMetricsCollector(DynamicDataSource dynamicDataSource, MeterRegistry meterRegistry) {
        this.dynamicDataSource = dynamicDataSource;
        this.meterRegistry = meterRegistry;
    }

    @PostConstruct
    public void registerMetrics() {
        Gauge.builder(PREFIX + ".total.count", dynamicDataSource,
                ds -> ds.getCurrentDataSources().size())
            .tag("type", "total")
            .description("Total number of registered tenant datasources")
            .register(meterRegistry);

        Gauge.builder(PREFIX + ".switch.count", switchCount, AtomicLong::get)
            .tag("type", "switch")
            .description("Total number of datasource switches")
            .register(meterRegistry);

        Gauge.builder(PREFIX + ".switch.failure.count", switchFailureCount, AtomicLong::get)
            .tag("type", "failure")
            .description("Total number of failed datasource switches")
            .register(meterRegistry);

        log.info("Registered Micrometer metrics with prefix '{}'", PREFIX);
    }

    public void recordSwitch(String tenantId) {
        switchCount.incrementAndGet();
    }

    public void recordSwitchFailure(String tenantId) {
        switchFailureCount.incrementAndGet();
    }

    public Timer.Sample startTimer() {
        return Timer.start(meterRegistry);
    }

    public void stopTimer(Timer.Sample sample, String tenantId) {
        Timer timer = tenantTimers.computeIfAbsent(tenantId, id ->
            Timer.builder(PREFIX + ".switch.duration")
                .tag("tenant", id)
                .description("Datasource switch duration")
                .publishPercentiles(0.5, 0.95, 0.99)
                .register(meterRegistry)
        );
        sample.stop(timer);
    }

    public void reportPoolMetrics() {
        Map<String, DataSource> dataSources = dynamicDataSource.getCurrentDataSources();
        for (Map.Entry<String, DataSource> entry : dataSources.entrySet()) {
            if (entry.getValue() instanceof HikariDataSource hikariDs) {
                String tenantTag = entry.getKey();
                Gauge.builder(PREFIX + ".pool.active", hikariDs,
                        ds -> ds.getHikariPoolMXBean().getActiveConnections())
                    .tag("tenant", tenantTag).tag("state", "active")
                    .description("Active connections in pool").register(meterRegistry);
                Gauge.builder(PREFIX + ".pool.idle", hikariDs,
                        ds -> ds.getHikariPoolMXBean().getIdleConnections())
                    .tag("tenant", tenantTag).tag("state", "idle")
                    .description("Idle connections in pool").register(meterRegistry);
                Gauge.builder(PREFIX + ".pool.waiting", hikariDs,
                        ds -> ds.getHikariPoolMXBean().getThreadsAwaitingConnection())
                    .tag("tenant", tenantTag).tag("state", "waiting")
                    .description("Threads waiting for connection").register(meterRegistry);
            }
        }
    }
}
