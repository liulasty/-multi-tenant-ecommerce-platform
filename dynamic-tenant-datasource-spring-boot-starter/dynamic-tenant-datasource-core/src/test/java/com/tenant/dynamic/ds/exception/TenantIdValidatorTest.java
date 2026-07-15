package com.tenant.dynamic.ds.exception;

import com.tenant.dynamic.ds.util.TenantIdValidator;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class TenantIdValidatorTest {

    @Test
    void shouldAcceptValidTenantIds() {
        assertTrue(TenantIdValidator.isValid("tenant-1"));
        assertTrue(TenantIdValidator.isValid("tenant_a"));
        assertTrue(TenantIdValidator.isValid("ACME_CORP_2024"));
        assertTrue(TenantIdValidator.isValid("a"));
    }

    @Test
    void shouldRejectInvalidTenantIds() {
        assertFalse(TenantIdValidator.isValid(null));
        assertFalse(TenantIdValidator.isValid(""));
        assertFalse(TenantIdValidator.isValid("tenant with spaces"));
        assertFalse(TenantIdValidator.isValid("tenant@#$%"));
        assertFalse(TenantIdValidator.isValid("a".repeat(65)));
    }

    @Test
    void shouldThrowOnInvalid() {
        assertThrows(IllegalArgumentException.class, () -> TenantIdValidator.validate("bad id!"));
    }
}
