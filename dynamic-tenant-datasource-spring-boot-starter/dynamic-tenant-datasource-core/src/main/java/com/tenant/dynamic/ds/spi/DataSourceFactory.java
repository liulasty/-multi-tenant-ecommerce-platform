package com.tenant.dynamic.ds.spi;

import com.tenant.dynamic.ds.util.DatasourceConfig;

import javax.sql.DataSource;

public interface DataSourceFactory {

    /** 根据配置创建数据源；返回 javax.sql.DataSource（不绑定具体连接池类型） */
    DataSource create(DatasourceConfig config);

    /** 验证数据源连接是否可用 */
    boolean validate(DatasourceConfig config);

    /** 销毁指定数据源，释放连接池资源 */
    void destroy(DataSource dataSource);
}
