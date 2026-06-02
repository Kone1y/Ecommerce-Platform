package com.ecommerce.search.dto;

import lombok.Data;

@Data
public class SearchRequest {

    private String keyword;
    private Long categoryId;
    private Double minPrice;
    private Double maxPrice;
    private Integer page = 1;
    private Integer size = 20;
    private String sort = "createTimeDesc";
}
