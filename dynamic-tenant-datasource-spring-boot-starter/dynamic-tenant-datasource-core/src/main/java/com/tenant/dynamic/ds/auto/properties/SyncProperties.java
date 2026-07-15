package com.tenant.dynamic.ds.auto.properties;

import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties(prefix = "tenant.datasource.sync")
public class SyncProperties {
    private boolean mqEnable = true;
    private String exchangeName = "tenant.ds.sync.exchange";
    private String routingKey = "tenant.ds.sync.routing";
    private String queueName = "tenant.ds.sync.queue";

    public boolean isMqEnable() { return mqEnable; }
    public void setMqEnable(boolean mqEnable) { this.mqEnable = mqEnable; }
    public String getExchangeName() { return exchangeName; }
    public void setExchangeName(String exchangeName) { this.exchangeName = exchangeName; }
    public String getRoutingKey() { return routingKey; }
    public void setRoutingKey(String routingKey) { this.routingKey = routingKey; }
    public String getQueueName() { return queueName; }
    public void setQueueName(String queueName) { this.queueName = queueName; }
}
