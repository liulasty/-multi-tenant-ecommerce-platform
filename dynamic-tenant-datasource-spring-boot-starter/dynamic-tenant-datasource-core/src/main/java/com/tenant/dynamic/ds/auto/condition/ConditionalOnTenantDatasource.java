package com.tenant.dynamic.ds.auto.condition;

import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import java.lang.annotation.*;

@Target({ElementType.TYPE, ElementType.METHOD})
@Retention(RetentionPolicy.RUNTIME)
@Documented
@ConditionalOnProperty(value = "tenant.datasource.enabled", havingValue = "true", matchIfMissing = true)
public @interface ConditionalOnTenantDatasource {
}
