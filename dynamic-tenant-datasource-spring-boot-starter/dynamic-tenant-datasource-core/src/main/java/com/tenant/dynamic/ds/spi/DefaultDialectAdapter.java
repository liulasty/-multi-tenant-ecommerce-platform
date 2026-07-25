package com.tenant.dynamic.ds.spi;

import java.util.LinkedHashMap;
import java.util.Map;

public class DefaultDialectAdapter implements DialectAdapter {

    private static final Map<String, DbEntry> URL_MAP = new LinkedHashMap<>();

    static {
        URL_MAP.put("jdbc:mysql:",       new DbEntry("MYSQL", "com.mysql.cj.jdbc.Driver",           "SELECT 1"));
        URL_MAP.put("jdbc:p6spy:mysql:", new DbEntry("MYSQL", "com.mysql.cj.jdbc.Driver",           "SELECT 1"));
        URL_MAP.put("jdbc:oracle:",      new DbEntry("ORACLE","oracle.jdbc.OracleDriver",            "SELECT 1 FROM DUAL"));
        URL_MAP.put("jdbc:p6spy:oracle:",new DbEntry("ORACLE","oracle.jdbc.OracleDriver",            "SELECT 1 FROM DUAL"));
        URL_MAP.put("jdbc:h2:",          new DbEntry("H2",    "org.h2.Driver",                       "SELECT 1"));
    }

    @Override
    public String getDatabaseType() {
        return "MYSQL";
    }

    @Override
    public boolean supports(String jdbcUrl) {
        if (jdbcUrl == null) return false;
        for (String prefix : URL_MAP.keySet()) {
            if (jdbcUrl.startsWith(prefix)) return true;
        }
        return false;
    }

    @Override
    public String getDriverClassName() {
        return "com.mysql.cj.jdbc.Driver";
    }

    @Override
    public String getValidationQuery() {
        return "SELECT 1";
    }

    public static String resolveDriverClassName(String jdbcUrl) {
        if (jdbcUrl == null) throw new IllegalArgumentException("Database URL must not be null");
        for (Map.Entry<String, DbEntry> entry : URL_MAP.entrySet()) {
            if (jdbcUrl.startsWith(entry.getKey())) {
                return entry.getValue().driverClassName;
            }
        }
        throw new IllegalArgumentException("Unsupported database URL: " + jdbcUrl);
    }

    public static String resolveValidationQuery(String jdbcUrl) {
        if (jdbcUrl == null) return "SELECT 1";
        for (Map.Entry<String, DbEntry> entry : URL_MAP.entrySet()) {
            if (jdbcUrl.startsWith(entry.getKey())) {
                return entry.getValue().validationQuery;
            }
        }
        return "SELECT 1";
    }

    private record DbEntry(String databaseType, String driverClassName, String validationQuery) {}
}
