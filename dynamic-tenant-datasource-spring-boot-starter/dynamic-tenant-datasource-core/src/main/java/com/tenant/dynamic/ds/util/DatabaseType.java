package com.tenant.dynamic.ds.util;

/**
 * @deprecated Phase1 SPI 重构过渡类，Phase2 完全移除，请使用 {@link com.tenant.dynamic.ds.spi.DialectAdapter} SPI 接口替代
 */
@Deprecated
public enum DatabaseType {
    MYSQL("com.mysql.cj.jdbc.Driver"),
    ORACLE("oracle.jdbc.OracleDriver"),
    H2("org.h2.Driver");

    private final String driverClassName;

    DatabaseType(String driverClassName) {
        this.driverClassName = driverClassName;
    }

    public String getDriverClassName() { return driverClassName; }

    public static DatabaseType fromUrl(String url) {
        if (url == null) throw new IllegalArgumentException("Database URL must not be null");
        if (url.startsWith("jdbc:mysql:") || url.startsWith("jdbc:p6spy:mysql:")) return MYSQL;
        if (url.startsWith("jdbc:oracle:") || url.startsWith("jdbc:p6spy:oracle:")) return ORACLE;
        if (url.startsWith("jdbc:h2:")) return H2;
        throw new IllegalArgumentException("Unsupported database URL: " + url);
    }
}
