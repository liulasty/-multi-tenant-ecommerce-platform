package com.tenant.ecommerce.admin.service;

import com.tenant.ecommerce.admin.dto.TenantDatasourceConfigRequest;
import com.tenant.ecommerce.admin.entity.TenantDatasourceConfig;

public interface TenantDatasourceService {

    TenantDatasourceConfig configureDatasource(TenantDatasourceConfigRequest request);

    TenantDatasourceConfig getDatasourceConfig(String tenantId);

    boolean validateConnection(String tenantId);

    void removeDatasource(String tenantId);
}
