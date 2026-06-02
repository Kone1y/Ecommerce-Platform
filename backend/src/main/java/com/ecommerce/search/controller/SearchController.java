package com.ecommerce.search.controller;

import com.ecommerce.common.result.PageResult;
import com.ecommerce.common.result.Result;
import com.ecommerce.search.dto.SearchRequest;
import com.ecommerce.search.dto.SearchResultVO;
import com.ecommerce.search.dto.SuggestVO;
import com.ecommerce.search.service.ProductSyncService;
import com.ecommerce.search.service.SearchService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/search")
@RequiredArgsConstructor
@Tag(name = "搜索服务", description = "商品搜索与搜索建议")
public class SearchController {

    private final SearchService searchService;
    private final ProductSyncService productSyncService;

    @GetMapping
    @Operation(summary = "商品搜索", description = "支持关键词搜索、分类筛选、价格区间、排序")
    public Result<PageResult<SearchResultVO>> search(
            @RequestParam(required = false) String keyword,
            @RequestParam(defaultValue = "1") Integer page,
            @RequestParam(defaultValue = "20") Integer size,
            @RequestParam(required = false) Long categoryId,
            @RequestParam(required = false) Double minPrice,
            @RequestParam(required = false) Double maxPrice,
            @RequestParam(defaultValue = "createTimeDesc") String sort) {
        SearchRequest request = new SearchRequest();
        request.setKeyword(keyword);
        request.setPage(page);
        request.setSize(size);
        request.setCategoryId(categoryId);
        request.setMinPrice(minPrice);
        request.setMaxPrice(maxPrice);
        request.setSort(sort);
        return Result.success(searchService.search(request));
    }

    @GetMapping("/suggest")
    @Operation(summary = "搜索建议", description = "输入关键词返回自动补全建议，最多10条")
    public Result<List<SuggestVO>> suggest(@RequestParam String keyword) {
        return Result.success(searchService.suggest(keyword));
    }

    @PostMapping("/reindex")
    @Operation(summary = "重建搜索索引", description = "全量重建Elasticsearch商品索引（管理后台）")
    @PreAuthorize("hasRole('ADMIN')")
    public Result<Void> reindex() {
        productSyncService.rebuildIndex();
        return Result.success();
    }
}
