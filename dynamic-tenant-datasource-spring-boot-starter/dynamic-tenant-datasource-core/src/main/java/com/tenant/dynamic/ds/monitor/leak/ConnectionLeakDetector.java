package com.tenant.dynamic.ds.monitor.leak;

import com.tenant.dynamic.ds.core.router.DynamicDataSource;
import com.zaxxer.hikari.HikariDataSource;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Scheduled;
import javax.sql.DataSource;
import java.util.Map;

public class ConnectionLeakDetector {

    private static final Logger log = LoggerFactory.getLogger(ConnectionLeakDetector.class);

    private final DynamicDataSource dynamicDataSource;

    public ConnectionLeakDetector(DynamicDataSource dynamicDataSource) {
        this.dynamicDataSource = dynamicDataSource;
    }

    @Scheduled(fixedDelayString = "${tenant.datasource.pool.leak-detection-threshold-ms:5000}")
    public void detectLeaks() {
        Map<String, DataSource> dataSources = dynamicDataSource.getCurrentDataSources();
        for (Map.Entry<String, DataSource> entry : dataSources.entrySet()) {
            if (entry.getValue() instanceof HikariDataSource hikariDs) {
                int activeConnections = hikariDs.getHikariPoolMXBean().getActiveConnections();
                int idleConnections = hikariDs.getHikariPoolMXBean().getIdleConnections();
                int totalConnections = hikariDs.getHikariPoolMXBean().getTotalConnections();
                int threadsAwaiting = hikariDs.getHikariPoolMXBean().getThreadsAwaitingConnection();

                if (activeConnections > hikariDs.getMaximumPoolSize() * 0.8) {
                    log.warn("High connection usage for tenant '{}': active={}, idle={}, total={}, awaiting={}",
                        entry.getKey(), activeConnections, idleConnections, totalConnections, threadsAwaiting);
                }
                if (threadsAwaiting > 0) {
                    log.warn("Threads waiting for connection for tenant '{}': {}", entry.getKey(), threadsAwaiting);
                }
            }
        }
    }
}
