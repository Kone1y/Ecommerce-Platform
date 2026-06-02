package com.ecommerce.cart.dto;

import jakarta.validation.constraints.Min;
import lombok.Data;

@Data
public class CartUpdateRequest {

    @Min(value = 1, message = "数量至少为1")
    private Integer quantity;

    /** 1-选中 0-未选中 */
    private Integer checked;
}
