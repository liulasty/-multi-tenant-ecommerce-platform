package com.tenant.ecommerce.admin.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.tenant.ecommerce.admin.entity.TenantFeatureFlag;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

import java.util.Optional;

@Mapper
public interface TenantFeatureFlagMapper extends BaseMapper<TenantFeatureFlag> {

    @Select("SELECT * FROM tenant_feature_flag WHERE tenant_id = #{tenantId} AND feature_key = #{featureKey}")
    Optional<TenantFeatureFlag> findByTenantIdAndFeatureKey(@Param("tenantId") String tenantId,
                                                             @Param("featureKey") String featureKey);
}
