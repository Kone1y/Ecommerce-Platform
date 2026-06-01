package com.ecommerce.category.dto;

import lombok.Data;
import java.util.List;

@Data
public class CategoryTreeResponse {
    private Long id;
    private Long parentId;
    private String name;
    private String icon;
    private Integer sort;
    private List<CategoryTreeResponse> children;

    public CategoryTreeResponse() {}

    public CategoryTreeResponse(Long id, Long parentId, String name, String icon, Integer sort) {
        this.id = id;
        this.parentId = parentId;
        this.name = name;
        this.icon = icon;
        this.sort = sort;
        this.children = new java.util.ArrayList<>(16);
    }
}
