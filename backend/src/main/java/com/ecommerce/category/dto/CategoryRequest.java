package com.ecommerce.category.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import lombok.Data;

@Data
public class CategoryRequest {
    @NotNull(message = "父分类ID不能为空")
    private Long parentId;
    @NotBlank(message = "分类名称不能为空")
    private String name;
    private String icon;
    private Integer sort;
}
