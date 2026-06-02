package com.ecommerce.cart.dto;

import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@Data
public class CartItemVO {

    private Long id;
    private Long productId;
    private Long skuId;
    private Integer quantity;
    private Integer checked;

    /** 商品名称 */
    private String productName;

    /** 商品主图 */
    private String productImage;

    /** SKU 名称（如：红色/XL） */
    private String skuName;

    /** SKU 单价 */
    private BigDecimal skuPrice;

    /** SKU 库存 */
    private Integer skuStock;

    /** 商品是否在售 1-上架 0-下架 */
    private Integer productStatus;

    private LocalDateTime createTime;
    private LocalDateTime updateTime;
}
