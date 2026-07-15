package com.tenant.ecommerce.admin.controller;

import com.tenant.ecommerce.admin.dto.TenantCreateRequest;
import com.tenant.ecommerce.admin.dto.TenantUpdateRequest;
import com.tenant.ecommerce.admin.entity.TenantInfo;
import com.tenant.ecommerce.admin.service.TenantService;
import com.tenant.ecommerce.common.api.PageRequest;
import com.tenant.ecommerce.common.api.PageResponse;
import com.tenant.ecommerce.common.api.Result;
import com.tenant.ecommerce.common.api.ResultCode;
import com.tenant.ecommerce.common.exception.BusinessException;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.LinkedHashMap;
import java.util.Map;

@Slf4j
@RestController
@RequestMapping("/api/admin/tenants")
@RequiredArgsConstructor
public class TenantController {

    private static final String PLATFORM_TENANT_ID = "tenant_platform";

    private final TenantService tenantService;

    @PostMapping
    public Result<Map<String, Object>> createTenant(
            @Valid @RequestBody TenantCreateRequest request,
            @RequestHeader("X-Tenant-Id") String xTenantId) {
        // Only platform tenant can create tenants
        if (!PLATFORM_TENANT_ID.equals(xTenantId)) {
            throw new BusinessException(ResultCode.FORBIDDEN, "Only platform admin can create tenants");
        }
        log.info("REST request to create tenant: tenantName={}", request.getTenantName());
        TenantInfo tenant = tenantService.createTenant(request);
        Map<String, Object> result = new LinkedHashMap<>();
        result.put("tenantId", tenant.getTenantId());
        result.put("tenantName", tenant.getTenantName());
        result.put("status", tenant.getStatus());
        return Result.success(result);
    }

    @PutMapping("/{id}")
    public Result<TenantInfo> updateTenant(@PathVariable Long id,
                                           @Valid @RequestBody TenantUpdateRequest request) {
        log.info("REST request to update tenant: id={}", id);
        TenantInfo tenant = tenantService.updateTenant(id, request);
        return Result.success(tenant);
    }

    @PutMapping("/tenantId/{tenantId}")
    public Result<TenantInfo> updateTenantByTenantId(@PathVariable String tenantId,
                                                     @Valid @RequestBody TenantUpdateRequest request) {
        log.info("REST request to update tenant by tenantId: {}", tenantId);
        TenantInfo tenant = tenantService.getTenantByTenantId(tenantId);
        TenantInfo updated = tenantService.updateTenant(tenant.getId(), request);
        return Result.success(updated);
    }

    @PutMapping("/{tenantId}/enable")
    public Result<Void> enableTenant(@PathVariable String tenantId) {
        log.info("REST request to enable tenant: tenantId={}", tenantId);
        tenantService.enableTenant(tenantId);
        return Result.success();
    }

    @PutMapping("/{tenantId}/disable")
    public Result<Void> disableTenant(@PathVariable String tenantId) {
        log.info("REST request to disable tenant: tenantId={}", tenantId);
        tenantService.disableTenant(tenantId);
        return Result.success();
    }

    @DeleteMapping("/{tenantId}")
    public Result<Void> deleteTenant(@PathVariable String tenantId) {
        log.info("REST request to delete tenant: tenantId={}", tenantId);
        tenantService.deleteTenant(tenantId);
        return Result.success();
    }

    @GetMapping("/{id}")
    public Result<TenantInfo> getTenantById(@PathVariable Long id) {
        log.info("REST request to get tenant by id: {}", id);
        TenantInfo tenant = tenantService.getTenantById(id);
        return Result.success(tenant);
    }

    @GetMapping("/tenantId/{tenantId}")
    public Result<TenantInfo> getTenantByTenantId(@PathVariable String tenantId) {
        log.info("REST request to get tenant by tenantId: {}", tenantId);
        TenantInfo tenant = tenantService.getTenantByTenantId(tenantId);
        return Result.success(tenant);
    }

    @GetMapping("/page")
    public Result<PageResponse<TenantInfo>> listTenants(
            @RequestParam(defaultValue = "1") int pageNum,
            @RequestParam(defaultValue = "10") int pageSize,
            @RequestParam(required = false) String sortField,
            @RequestParam(required = false) String sortOrder,
            @RequestParam(required = false) String keyword,
            @RequestParam(required = false) Integer status) {
        PageRequest pageRequest = new PageRequest();
        pageRequest.setPageNum(pageNum);
        pageRequest.setPageSize(pageSize);
        pageRequest.setSortField(sortField);
        pageRequest.setSortOrder(sortOrder);
        log.info("REST request to list tenants: page={}, size={}, keyword={}, status={}",
                pageNum, pageSize, keyword, status);
        PageResponse<TenantInfo> result = tenantService.listTenants(pageRequest, keyword, status);
        return Result.success(result);
    }
}
