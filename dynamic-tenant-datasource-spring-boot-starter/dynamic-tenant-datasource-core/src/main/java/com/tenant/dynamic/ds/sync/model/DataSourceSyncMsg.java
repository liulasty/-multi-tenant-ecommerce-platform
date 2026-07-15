package com.tenant.dynamic.ds.sync.model;

import com.tenant.dynamic.ds.util.DatasourceConfig;
import java.io.Serializable;
import java.time.Instant;
import java.util.UUID;

public class DataSourceSyncMsg implements Serializable {

    public enum Operation { ADD, UPDATE, DELETE }

    private String messageId;
    private Operation operation;
    private String tenantId;
    private DatasourceConfig datasourceConfig;
    private Instant timestamp;
    private String sourceInstance;

    public DataSourceSyncMsg() {}

    public DataSourceSyncMsg(Operation operation, String tenantId, DatasourceConfig datasourceConfig) {
        this.messageId = UUID.randomUUID().toString();
        this.operation = operation;
        this.tenantId = tenantId;
        this.datasourceConfig = datasourceConfig;
        this.timestamp = Instant.now();
    }

    public String getMessageId() { return messageId; }
    public void setMessageId(String messageId) { this.messageId = messageId; }
    public Operation getOperation() { return operation; }
    public void setOperation(Operation operation) { this.operation = operation; }
    public String getTenantId() { return tenantId; }
    public void setTenantId(String tenantId) { this.tenantId = tenantId; }
    public DatasourceConfig getDatasourceConfig() { return datasourceConfig; }
    public void setDatasourceConfig(DatasourceConfig datasourceConfig) { this.datasourceConfig = datasourceConfig; }
    public Instant getTimestamp() { return timestamp; }
    public void setTimestamp(Instant timestamp) { this.timestamp = timestamp; }
    public String getSourceInstance() { return sourceInstance; }
    public void setSourceInstance(String sourceInstance) { this.sourceInstance = sourceInstance; }
}
