package com.tenant.ecommerce.admin.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.tenant.dynamic.ds.core.pool.DataSourceFactory;
import com.tenant.dynamic.ds.core.router.DynamicDataSource;
import com.tenant.dynamic.ds.sync.model.DataSourceSyncMsg;
import com.tenant.dynamic.ds.sync.rabbit.DataSourceSyncProducer;
import com.tenant.dynamic.ds.util.DatasourceConfig;
import com.tenant.ecommerce.admin.config.TenantDefaultAdminProperties;
import com.tenant.ecommerce.admin.dto.TenantCreateRequest;
import com.tenant.ecommerce.admin.dto.TenantUpdateRequest;
import com.tenant.ecommerce.admin.entity.TenantDatasourceConfig;
import com.tenant.ecommerce.admin.entity.TenantInfo;
import com.tenant.ecommerce.admin.mapper.TenantDatasourceConfigMapper;
import com.tenant.ecommerce.admin.mapper.TenantInfoMapper;
import com.tenant.ecommerce.admin.service.TenantService;
import com.tenant.ecommerce.common.api.PageRequest;
import com.tenant.ecommerce.common.api.PageResponse;
import com.tenant.ecommerce.common.api.ResultCode;
import com.tenant.ecommerce.common.constant.TenantStatus;
import com.tenant.ecommerce.common.exception.BusinessException;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.io.ClassPathResource;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.jdbc.datasource.DataSourceUtils;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StreamUtils;
import org.springframework.util.StringUtils;

import javax.sql.DataSource;
import java.nio.charset.StandardCharsets;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.Statement;
import java.time.LocalDateTime;
import java.util.List;
import java.util.concurrent.TimeUnit;

@Slf4j
@Service
@RequiredArgsConstructor
public class TenantServiceImpl implements TenantService {

    private static final String TENANT_STATUS_PREFIX = "tenant:status:";

    private final Object tenantIdLock = new Object();

    private final TenantInfoMapper tenantInfoMapper;
    private final TenantDatasourceConfigMapper tenantDatasourceConfigMapper;
    private final DynamicDataSource dynamicDataSource;
    private final DataSourceFactory dataSourceFactory;
    private final StringRedisTemplate stringRedisTemplate;
    private final DataSourceSyncProducer dataSourceSyncProducer;
    private final TenantDefaultAdminProperties defaultAdminProperties;

    @Value("${tenant.db.host:localhost}")
    private String dbHost;

    @Value("${tenant.db.port:3306}")
    private int dbPort;

    @Value("${tenant.db.username:root}")
    private String dbUsername;

    @Value("${tenant.db.password:root}")
    private String dbPassword;

    @Override
    public TenantInfo createTenant(TenantCreateRequest request) {
        // ① Generate unique tenant ID (synchronized to prevent race conditions)
        String tenantId = generateTenantId();
        String dbName = "tenant_" + tenantId;

        log.info("Starting tenant creation: tenantId={}, tenantName={}, db={}", tenantId, request.getTenantName(), dbName);

        // ② Create physical database and initialize schema (DDL, outside transaction)
        try {
            createTenantDatabase(dbName);
            executeTenantSchema(dbName, tenantId);
            log.info("Database '{}' created and schema initialized for tenant '{}'", dbName, tenantId);
        } catch (Exception e) {
            log.error("Failed to create database or initialize schema for tenant '{}': {}", tenantId, e.getMessage(), e);
            throw new BusinessException(ResultCode.INTERNAL_ERROR.getCode(),
                    "Failed to create tenant database: " + e.getMessage());
        }

        // ③ Insert platform DB records with status=CREATING (not yet fully operational)
        TenantInfo tenant;
        TenantDatasourceConfig dsConfig;
        try {
            // Insert with CREATING status so partial failure is detectable
            tenant = saveTenantInfo(tenantId, request, TenantStatus.CREATING.getCode());
            dsConfig = saveDatasourceConfig(tenantId, dbName);
            log.info("Platform DB records created for tenant '{}' with status=CREATING", tenantId);
        } catch (Exception e) {
            log.error("Failed to save platform records for tenant '{}': {}", tenantId, e.getMessage(), e);
            // Attempt to drop orphan database
            dropTenantDatabase(dbName);
            log.info("Cleaned up orphan database '{}' for tenant '{}'", dbName, tenantId);
            throw new BusinessException(ResultCode.INTERNAL_ERROR.getCode(),
                    "Failed to save tenant configuration: " + e.getMessage());
        }

        try {
            // ④ Register datasource in DynamicDataSource
            DatasourceConfig dsRegConfig = new DatasourceConfig(tenantId,
                    dsConfig.getDbUrl(), dsConfig.getDbUsername(), dsConfig.getDbPassword());
            dsRegConfig.setDriverClassName(dsConfig.getDriverClassName());
            dsRegConfig.setMaxPoolSize(dsConfig.getMaxPoolSize());
            dynamicDataSource.addDataSource(tenantId, dsRegConfig);
            log.info("Datasource registered locally for tenant '{}'", tenantId);

            // ⑤ All critical steps succeeded — mark as ENABLED in platform DB
            markTenantEnabled(tenant);
            log.info("Tenant '{}' marked as ENABLED", tenantId);

            // ⑥ Send MQ sync event (non-critical — failure won't block creation)
            try {
                DatasourceConfig syncConfig = new DatasourceConfig(tenantId,
                        dsConfig.getDbUrl(), dsConfig.getDbUsername(), dsConfig.getDbPassword());
                syncConfig.setDriverClassName(dsConfig.getDriverClassName());
                syncConfig.setMaxPoolSize(dsConfig.getMaxPoolSize());
                DataSourceSyncMsg syncMsg = new DataSourceSyncMsg(
                        DataSourceSyncMsg.Operation.ADD, tenantId, syncConfig);
                dataSourceSyncProducer.sendSyncMessage(syncMsg);
                log.info("MQ sync event published for tenant '{}'", tenantId);
            } catch (Exception e) {
                log.warn("Failed to send MQ sync event for tenant '{}': {}. Other instances may need manual refresh.",
                        tenantId, e.getMessage());
            }

            // ⑦ Cache tenant status in Redis for gateway filter (non-critical)
            try {
                stringRedisTemplate.opsForValue().set(
                        TENANT_STATUS_PREFIX + tenantId,
                        String.valueOf(TenantStatus.ENABLED.getCode()),
                        1, TimeUnit.HOURS);
            } catch (Exception e) {
                log.warn("Failed to cache tenant status in Redis for '{}': {}", tenantId, e.getMessage());
            }

            // ⑧ Insert default admin account (if enabled)
            insertDefaultAdmin(dbName, tenantId);

            log.info("Tenant '{}' ('{}') created successfully", tenantId, request.getTenantName());
            return tenant;

        } catch (Exception e) {
            // Datasource registration failed — mark tenant as CREATION_FAILED
            log.error("Failed to activate datasource for tenant '{}': {}", tenantId, e.getMessage(), e);
            markTenantFailed(tenantId, e.getMessage());
            throw new BusinessException(ResultCode.INTERNAL_ERROR.getCode(),
                    "Failed to activate tenant datasource: " + e.getMessage());
        }
    }

    /**
     * Auto-generate a unique tenant ID in the format T{serial} (e.g. T001, T002).
     * Synchronized to prevent concurrent requests from generating the same ID.
     */
    private synchronized String generateTenantId() {
        LambdaQueryWrapper<TenantInfo> wrapper = new LambdaQueryWrapper<>();
        wrapper.orderByDesc(TenantInfo::getId);
        wrapper.last("LIMIT 1");
        TenantInfo last = tenantInfoMapper.selectOne(wrapper);
        int nextId = (last != null) ? last.getId().intValue() + 1 : 1;
        return "T" + String.format("%03d", nextId);
    }

    /**
     * Create the physical MySQL database for the tenant.
     */
    private void createTenantDatabase(String dbName) throws Exception {
        String url = "jdbc:mysql://" + dbHost + ":" + dbPort
                + "?useSSL=false&serverTimezone=Asia/Shanghai&allowPublicKeyRetrieval=true";
        try (Connection conn = DriverManager.getConnection(url, dbUsername, dbPassword);
             Statement stmt = conn.createStatement()) {
            stmt.execute("CREATE DATABASE IF NOT EXISTS `" + dbName
                    + "` DEFAULT CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci");
        }
    }

    /**
     * Execute the tenant template schema SQL against the newly created tenant database.
     */
    private void executeTenantSchema(String dbName, String tenantId) throws Exception {
        ClassPathResource resource = new ClassPathResource("sql/tenant-template-schema.sql");
        String sql = StreamUtils.copyToString(resource.getInputStream(), StandardCharsets.UTF_8);
        // Replace placeholder {TENANT_ID} with the actual tenant ID
        sql = sql.replace("{TENANT_ID}", tenantId);

        String url = "jdbc:mysql://" + dbHost + ":" + dbPort + "/" + dbName
                + "?useSSL=false&serverTimezone=Asia/Shanghai&allowPublicKeyRetrieval=true&allowMultiQueries=true";
        try (Connection conn = DriverManager.getConnection(url, dbUsername, dbPassword);
             Statement stmt = conn.createStatement()) {
            // Split by semicolon and execute each statement individually
            // (DriverManager's executeBatch may not handle all multi-statement cases)
            stmt.execute(sql);
        }
    }

    /**
     * 为新租户插入默认管理员账号。
     * 幂等判断: 账号已存在则跳过, 不报错。
     */
    private void insertDefaultAdmin(String dbName, String tenantId) {
        if (!defaultAdminProperties.isEnabled()) {
            log.info("Default admin creation disabled for tenant '{}'", tenantId);
            return;
        }

        String username = defaultAdminProperties.getUsernamePattern()
                .replace("{tenantId}", tenantId);
        String password = defaultAdminProperties.getInitialPassword();
        boolean forceChangePwd = defaultAdminProperties.isForceChangePassword();

        String url = "jdbc:mysql://" + dbHost + ":" + dbPort + "/" + dbName
                + "?useSSL=false&serverTimezone=Asia/Shanghai&allowPublicKeyRetrieval=true";

        try (Connection conn = DriverManager.getConnection(url, dbUsername, dbPassword);
             PreparedStatement checkStmt = conn.prepareStatement(
                     "SELECT COUNT(*) FROM `user` WHERE username = ?")) {
            checkStmt.setString(1, username);
            ResultSet rs = checkStmt.executeQuery();
            rs.next();
            if (rs.getInt(1) > 0) {
                log.info("Default admin already exists for tenant '{}', skipping", tenantId);
                return; // 幂等: 已存在则跳过
            }

            // BCrypt 加密密码
            String hashedPwd = new org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder()
                    .encode(password);

            try (PreparedStatement insertStmt = conn.prepareStatement(
                    "INSERT INTO `user` (username, password_hash, nick_name, status, need_change_pwd) VALUES (?, ?, ?, 1, ?)")) {
                insertStmt.setString(1, username);
                insertStmt.setString(2, hashedPwd);
                insertStmt.setString(3, "管理员");
                insertStmt.setInt(4, forceChangePwd ? 1 : 0);
                insertStmt.executeUpdate();
                log.info("Default admin created for tenant '{}': username={}", tenantId, username);
            }
        } catch (Exception e) {
            log.warn("Failed to create default admin for tenant '{}': {}", tenantId, e.getMessage());
            // 不阻断创建租户流程, 仅记录警告
        }
    }

    /**
     * Drop tenant database (for cleanup on creation failure).
     */
    private void dropTenantDatabase(String dbName) {
        try {
            String url = "jdbc:mysql://" + dbHost + ":" + dbPort
                    + "?useSSL=false&serverTimezone=Asia/Shanghai&allowPublicKeyRetrieval=true";
            try (Connection conn = DriverManager.getConnection(url, dbUsername, dbPassword);
                 Statement stmt = conn.createStatement()) {
                stmt.execute("DROP DATABASE IF EXISTS `" + dbName + "`");
            }
        } catch (Exception e) {
            log.warn("Failed to drop orphan database '{}': {}", dbName, e.getMessage());
        }
    }

    /**
     * Mark tenant as ENABLED in platform DB after all critical creation steps succeed.
     */
    private void markTenantEnabled(TenantInfo tenant) {
        tenant.setStatus(TenantStatus.ENABLED.getCode());
        tenant.setUpdateTime(LocalDateTime.now());
        tenantInfoMapper.updateById(tenant);
    }

    /**
     * Mark tenant as CREATION_FAILED when datasource registration fails.
     */
    private void markTenantFailed(String tenantId, String reason) {
        try {
            LambdaQueryWrapper<TenantInfo> wrapper = new LambdaQueryWrapper<>();
            wrapper.eq(TenantInfo::getTenantId, tenantId);
            TenantInfo tenant = tenantInfoMapper.selectOne(wrapper);
            if (tenant != null) {
                tenant.setStatus(TenantStatus.CREATION_FAILED.getCode());
                tenant.setUpdateTime(LocalDateTime.now());
                tenantInfoMapper.updateById(tenant);
                log.info("Tenant '{}' marked as CREATION_FAILED: {}", tenantId, reason);
            }
        } catch (Exception e) {
            log.warn("Failed to mark tenant '{}' as CREATION_FAILED: {}", tenantId, e.getMessage());
        }
    }

    /**
     * Insert tenant info record into platform database.
     */
    @Transactional(rollbackFor = Exception.class)
    public TenantInfo saveTenantInfo(String tenantId, TenantCreateRequest request) {
        return saveTenantInfo(tenantId, request, TenantStatus.ENABLED.getCode());
    }

    @Transactional(rollbackFor = Exception.class)
    public TenantInfo saveTenantInfo(String tenantId, TenantCreateRequest request, Integer initialStatus) {
        // Duplicate check
        LambdaQueryWrapper<TenantInfo> checkWrapper = new LambdaQueryWrapper<>();
        checkWrapper.eq(TenantInfo::getTenantId, tenantId);
        if (tenantInfoMapper.selectCount(checkWrapper) > 0) {
            throw new BusinessException(ResultCode.BAD_REQUEST.getCode(),
                    "Tenant ID '" + tenantId + "' already exists");
        }

        TenantInfo tenant = TenantInfo.builder()
                .tenantId(tenantId)
                .tenantName(request.getTenantName())
                .contactName(request.getContactName())
                .contactPhone(request.getContactPhone())
                .status(initialStatus)
                .createTime(LocalDateTime.now())
                .updateTime(LocalDateTime.now())
                .build();
        tenantInfoMapper.insert(tenant);
        return tenant;
    }

    /**
     * Insert datasource config record into platform database.
     */
    @Transactional(rollbackFor = Exception.class)
    public TenantDatasourceConfig saveDatasourceConfig(String tenantId, String dbName) {
        String dbUrl = "jdbc:mysql://" + dbHost + ":" + dbPort + "/" + dbName
                + "?useSSL=false&serverTimezone=Asia/Shanghai&allowPublicKeyRetrieval=true&characterEncoding=UTF-8";

        TenantDatasourceConfig dsConfig = TenantDatasourceConfig.builder()
                .tenantId(tenantId)
                .dbUrl(dbUrl)
                .dbUsername(dbUsername)
                .dbPassword(dbPassword)
                .driverClassName("com.mysql.cj.jdbc.Driver")
                .maxPoolSize(10)
                .createTime(LocalDateTime.now())
                .updateTime(LocalDateTime.now())
                .build();
        tenantDatasourceConfigMapper.insert(dsConfig);
        return dsConfig;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public TenantInfo updateTenant(Long id, TenantUpdateRequest request) {
        TenantInfo tenant = tenantInfoMapper.selectById(id);
        if (tenant == null) {
            throw new BusinessException(ResultCode.NOT_FOUND.getCode(),
                    "Tenant not found with id: " + id);
        }

        if (StringUtils.hasText(request.getTenantName())) {
            tenant.setTenantName(request.getTenantName());
        }
        if (StringUtils.hasText(request.getContactName())) {
            tenant.setContactName(request.getContactName());
        }
        if (StringUtils.hasText(request.getContactPhone())) {
            tenant.setContactPhone(request.getContactPhone());
        }
        if (StringUtils.hasText(request.getContactEmail())) {
            tenant.setContactEmail(request.getContactEmail());
        }
        if (request.getExpireTime() != null) {
            tenant.setExpireTime(request.getExpireTime());
        }
        if (request.getMaxUserCount() != null) {
            tenant.setMaxUserCount(request.getMaxUserCount());
        }
        if (StringUtils.hasText(request.getRemark())) {
            tenant.setRemark(request.getRemark());
        }
        tenant.setUpdateTime(LocalDateTime.now());

        tenantInfoMapper.updateById(tenant);
        log.info("Updated tenant: id={}, tenantId={}", id, tenant.getTenantId());
        return tenant;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void enableTenant(String tenantId) {
        TenantInfo tenant = findTenantByTenantId(tenantId);
        if (tenant.getStatus().equals(TenantStatus.ENABLED.getCode())) {
            throw new BusinessException(ResultCode.BAD_REQUEST.getCode(),
                    "Tenant '" + tenantId + "' is already enabled");
        }
        tenant.setStatus(TenantStatus.ENABLED.getCode());
        tenant.setUpdateTime(LocalDateTime.now());
        tenantInfoMapper.updateById(tenant);
        stringRedisTemplate.opsForValue().set(
                TENANT_STATUS_PREFIX + tenantId,
                String.valueOf(TenantStatus.ENABLED.getCode()),
                1, TimeUnit.HOURS);
        log.info("Enabled tenant: tenantId={}", tenantId);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void disableTenant(String tenantId) {
        TenantInfo tenant = findTenantByTenantId(tenantId);
        if (tenant.getStatus().equals(TenantStatus.DISABLED.getCode())) {
            throw new BusinessException(ResultCode.BAD_REQUEST.getCode(),
                    "Tenant '" + tenantId + "' is already disabled");
        }
        tenant.setStatus(TenantStatus.DISABLED.getCode());
        tenant.setUpdateTime(LocalDateTime.now());
        tenantInfoMapper.updateById(tenant);
        stringRedisTemplate.opsForValue().set(
                TENANT_STATUS_PREFIX + tenantId,
                String.valueOf(TenantStatus.DISABLED.getCode()));
        log.info("Disabled tenant: tenantId={}", tenantId);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void deleteTenant(String tenantId) {
        TenantInfo tenant = findTenantByTenantId(tenantId);

        dynamicDataSource.removeDataSource(tenantId);
        log.info("Removed datasource for tenant '{}' from DynamicDataSource", tenantId);

        LambdaQueryWrapper<TenantDatasourceConfig> dsWrapper = new LambdaQueryWrapper<>();
        dsWrapper.eq(TenantDatasourceConfig::getTenantId, tenantId);
        tenantDatasourceConfigMapper.delete(dsWrapper);

        tenantInfoMapper.deleteById(tenant.getId());
        log.info("Deleted tenant: tenantId={}", tenantId);
    }

    @Override
    public TenantInfo getTenantById(Long id) {
        TenantInfo tenant = tenantInfoMapper.selectById(id);
        if (tenant == null) {
            throw new BusinessException(ResultCode.NOT_FOUND.getCode(),
                    "Tenant not found with id: " + id);
        }
        return tenant;
    }

    @Override
    public TenantInfo getTenantByTenantId(String tenantId) {
        return findTenantByTenantId(tenantId);
    }

    @Override
    public PageResponse<TenantInfo> listTenants(PageRequest pageRequest, String keyword, Integer status) {
        Page<TenantInfo> page = new Page<>(pageRequest.getPageNum(), pageRequest.getPageSize());

        LambdaQueryWrapper<TenantInfo> wrapper = new LambdaQueryWrapper<>();
        if (StringUtils.hasText(keyword)) {
            wrapper.like(TenantInfo::getTenantName, keyword)
                    .or()
                    .like(TenantInfo::getTenantId, keyword)
                    .or()
                    .like(TenantInfo::getContactName, keyword)
                    .or()
                    .like(TenantInfo::getContactEmail, keyword);
        }
        if (status != null) {
            wrapper.eq(TenantInfo::getStatus, status);
        }
        if (StringUtils.hasText(pageRequest.getSortField())) {
            boolean asc = "asc".equalsIgnoreCase(pageRequest.getSortOrder());
            String sortField = sanitizeSortField(pageRequest.getSortField());
            wrapper.last("ORDER BY " + sortField + (asc ? " ASC" : " DESC"));
        } else {
            wrapper.orderByDesc(TenantInfo::getCreateTime);
        }

        IPage<TenantInfo> result = tenantInfoMapper.selectPage(page, wrapper);
        return PageResponse.of(result.getTotal(), (int) result.getCurrent(),
                (int) result.getSize(), result.getRecords());
    }

    @Override
    public List<TenantInfo> listAllTenants() {
        return tenantInfoMapper.selectList(null);
    }

    private TenantInfo findTenantByTenantId(String tenantId) {
        LambdaQueryWrapper<TenantInfo> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(TenantInfo::getTenantId, tenantId);
        TenantInfo tenant = tenantInfoMapper.selectOne(wrapper);
        if (tenant == null) {
            throw new BusinessException(ResultCode.NOT_FOUND.getCode(),
                    "Tenant not found with tenantId: " + tenantId);
        }
        return tenant;
    }

    private static final java.util.Set<String> ALLOWED_SORT_FIELDS = java.util.Set.of(
            "id", "tenant_id", "tenant_name", "status",
            "create_time", "update_time", "expire_time",
            "contact_name", "max_user_count"
    );

    private String sanitizeSortField(String input) {
        if (input == null || input.isBlank()) {
            return "create_time";
        }
        String snakeCase = input.replaceAll("([a-z])([A-Z])", "$1_$2").toLowerCase();
        if (ALLOWED_SORT_FIELDS.contains(snakeCase)) {
            return snakeCase;
        }
        log.warn("Invalid sort field rejected: '{}' (snake_case: '{}'), falling back to 'create_time'", input, snakeCase);
        return "create_time";
    }
}
