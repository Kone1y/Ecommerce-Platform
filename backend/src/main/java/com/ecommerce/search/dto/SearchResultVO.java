package com.ecommerce.search.dto;

import lombok.Data;

@Data
public class SearchResultVO {

    private Long id;
    private String name;
    private String description;
    private Long categoryId;
    private String categoryName;
    private String mainImage;
    private Double price;
    private Integer saleCount;
    private String highlightName;
}
