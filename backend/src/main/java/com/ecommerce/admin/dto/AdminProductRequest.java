package com.ecommerce.admin.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.Data;

import java.math.BigDecimal;
import java.util.List;

@Data
public class AdminProductRequest {

    @NotBlank(message = "商品名称不能为空")
    @Size(max = 200, message = "商品名称不能超过200个字符")
    private String name;

    @NotNull(message = "分类ID不能为空")
    private Long categoryId;

    private String mainImage;

    private List<String> images;

    @NotBlank(message = "商品描述不能为空")
    private String description;

    @NotNull(message = "商品价格不能为空")
    private BigDecimal price;

    /** 商品状态：1-上架 0-下架 */
    private Integer status = 0;

    /** SKU 列表 */
    private List<SkuDTO> skuList;

    @Data
    public static class SkuDTO {

        @NotBlank(message = "SKU名称不能为空")
        private String skuName;

        @NotNull(message = "SKU价格不能为空")
        private BigDecimal price;

        @NotNull(message = "SKU库存不能为空")
        private Integer stock;
    }
}
