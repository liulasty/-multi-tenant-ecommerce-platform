package com.tenant.dynamic.ds.spi;

public interface DialectAdapter {

    /** 声明支持的数据库类型标识，如 "MYSQL", "ORACLE", "H2"（对接 MyBatis-Plus DbType 时取大写映射） */
    String getDatabaseType();

    /** 从 JDBC URL 判断是否能由此适配器处理 */
    boolean supports(String jdbcUrl);

    /** 获取驱动类名 */
    String getDriverClassName();

    /** 获取验证查询 SQL（如 SELECT 1、SELECT 1 FROM DUAL） */
    String getValidationQuery();
}
