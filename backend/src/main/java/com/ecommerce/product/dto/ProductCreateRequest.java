package com.ecommerce.product.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import lombok.Data;
import java.math.BigDecimal;
import java.util.List;
import java.util.Map;

@Data
public class ProductCreateRequest {
    @NotBlank(message = "商品名称不能为空")
    private String name;
    private String description;
    @NotNull(message = "分类ID不能为空")
    private Long categoryId;
    private String mainImage;
    private List<String> images;
    @NotNull(message = "商品价格不能为空")
    @Positive(message = "商品价格必须大于0")
    private BigDecimal price;
    private List<SkuCreateItem> skuList;

    @Data
    public static class SkuCreateItem {
        @NotBlank(message = "SKU名称不能为空")
        private String skuName;
        @NotNull(message = "SKU价格不能为空")
        @Positive(message = "SKU价格必须大于0")
        private BigDecimal price;
        @NotNull(message = "SKU库存不能为空")
        private Integer stock;
        private Map<String, String> attributes;
    }
}
