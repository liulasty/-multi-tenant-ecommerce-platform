package com.tenant.ecommerce.admin.service;

import com.tenant.ecommerce.admin.dto.TenantCreateRequest;
import com.tenant.ecommerce.admin.dto.TenantUpdateRequest;
import com.tenant.ecommerce.admin.entity.TenantInfo;
import com.tenant.ecommerce.common.api.PageRequest;
import com.tenant.ecommerce.common.api.PageResponse;

import java.util.List;

public interface TenantService {

    TenantInfo createTenant(TenantCreateRequest request);

    TenantInfo updateTenant(Long id, TenantUpdateRequest request);

    void enableTenant(String tenantId);

    void disableTenant(String tenantId);

    void deleteTenant(String tenantId);

    TenantInfo getTenantById(Long id);

    TenantInfo getTenantByTenantId(String tenantId);

    PageResponse<TenantInfo> listTenants(PageRequest pageRequest, String keyword, Integer status);

    List<TenantInfo> listAllTenants();
}
