package com.tenant.dynamic.ds.spi;

import com.tenant.dynamic.ds.sync.model.DataSourceSyncMsg;

public interface SyncProvider {

    /** 广播配置变更消息到其他节点 */
    void broadcast(DataSourceSyncMsg message);

    /** 注册本地消息处理器（节点收到广播后的回调） */
    void registerHandler(SyncHandler handler);

    @FunctionalInterface
    interface SyncHandler {
        void onMessage(DataSourceSyncMsg message);
    }
}
