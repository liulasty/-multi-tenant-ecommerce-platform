package com.tenant.dynamic.ds.exception;

public class DataSourceConnectException extends TenantException {
    public DataSourceConnectException(String datasourceKey, Throwable cause) {
        super(TenantExceptionCode.DATASOURCE_CONNECT_FAIL, cause, datasourceKey);
    }
}
