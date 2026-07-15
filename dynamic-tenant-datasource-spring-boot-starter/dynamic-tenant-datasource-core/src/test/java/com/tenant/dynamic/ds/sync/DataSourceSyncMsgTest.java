package com.tenant.dynamic.ds.sync;

import com.tenant.dynamic.ds.sync.model.DataSourceSyncMsg;
import com.tenant.dynamic.ds.sync.model.DataSourceSyncMsg.Operation;
import com.tenant.dynamic.ds.util.DatasourceConfig;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class DataSourceSyncMsgTest {

    @Test
    void shouldCreateAddMessage() {
        DatasourceConfig config = new DatasourceConfig("tenant-sync", "jdbc:h2:mem:syncdb", "sa", "");
        DataSourceSyncMsg msg = new DataSourceSyncMsg(Operation.ADD, "tenant-sync", config);
        assertNotNull(msg.getMessageId());
        assertEquals(Operation.ADD, msg.getOperation());
        assertEquals("tenant-sync", msg.getTenantId());
        assertNotNull(msg.getTimestamp());
    }

    @Test
    void shouldCreateDeleteMessage() {
        DataSourceSyncMsg msg = new DataSourceSyncMsg(Operation.DELETE, "tenant-del", null);
        assertEquals(Operation.DELETE, msg.getOperation());
        assertEquals("tenant-del", msg.getTenantId());
        assertNull(msg.getDatasourceConfig());
    }

    @Test
    void shouldHaveUniqueMessageIds() {
        DatasourceConfig config = new DatasourceConfig("t1", "jdbc:h2:mem:t1", "sa", "");
        DataSourceSyncMsg msg1 = new DataSourceSyncMsg(Operation.ADD, "t1", config);
        DataSourceSyncMsg msg2 = new DataSourceSyncMsg(Operation.ADD, "t1", config);
        assertNotNull(msg1.getMessageId());
        assertNotNull(msg2.getMessageId());
        assertNotEquals(msg1.getMessageId(), msg2.getMessageId());
    }
}
