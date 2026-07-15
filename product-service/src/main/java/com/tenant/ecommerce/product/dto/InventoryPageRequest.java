package com.tenant.ecommerce.product.dto;

import com.tenant.ecommerce.common.api.PageRequest;
import lombok.Data;
import lombok.EqualsAndHashCode;

@Data
@EqualsAndHashCode(callSuper = true)
public class InventoryPageRequest extends PageRequest {

    private String productName;
}
