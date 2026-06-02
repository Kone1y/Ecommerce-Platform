package com.ecommerce.search.service;

import com.ecommerce.common.result.PageResult;
import com.ecommerce.search.document.ProductDocument;
import com.ecommerce.search.dto.SearchRequest;
import com.ecommerce.search.dto.SearchResultVO;
import com.ecommerce.search.dto.SuggestVO;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.data.elasticsearch.client.elc.NativeQuery;
import org.springframework.data.elasticsearch.core.ElasticsearchOperations;
import org.springframework.data.elasticsearch.core.SearchHit;
import org.springframework.data.elasticsearch.core.SearchHits;
import org.springframework.data.elasticsearch.core.query.HighlightQuery;
import org.springframework.data.elasticsearch.core.query.highlight.Highlight;
import org.springframework.data.elasticsearch.core.query.highlight.HighlightField;
import org.springframework.data.elasticsearch.core.query.highlight.HighlightFieldParameters;
import org.springframework.stereotype.Service;

import co.elastic.clients.elasticsearch._types.query_dsl.BoolQuery;
import co.elastic.clients.elasticsearch._types.query_dsl.RangeQuery;
import co.elastic.clients.elasticsearch._types.query_dsl.TextQueryType;

import java.util.List;

@Slf4j
@Service
@RequiredArgsConstructor
public class SearchService {

    private final ElasticsearchOperations elasticsearchOperations;

    public PageResult<SearchResultVO> search(SearchRequest request) {
        BoolQuery.Builder boolBuilder = new BoolQuery.Builder();

        if (request.getKeyword() != null && !request.getKeyword().isBlank()) {
            boolBuilder.must(m -> m.multiMatch(mm -> mm
                    .fields("name^3", "description", "categoryName^2", "skuNames")
                    .query(request.getKeyword())
                    .type(TextQueryType.BestFields)
            ));
        }

        boolBuilder.filter(f -> f.term(t -> t.field("status").value(1)));

        if (request.getCategoryId() != null) {
            boolBuilder.filter(f -> f.term(t -> t.field("categoryId").value(request.getCategoryId())));
        }

        if (request.getMinPrice() != null || request.getMaxPrice() != null) {
            RangeQuery.Builder rangeBuilder = new RangeQuery.Builder().field("price");
            if (request.getMinPrice() != null) {
                rangeBuilder.gte(co.elastic.clients.json.JsonData.of(request.getMinPrice()));
            }
            if (request.getMaxPrice() != null) {
                rangeBuilder.lte(co.elastic.clients.json.JsonData.of(request.getMaxPrice()));
            }
            boolBuilder.filter(f -> f.range(rangeBuilder.build()));
        }

        Sort sort = buildSort(request.getSort());
        int pageIndex = Math.max(0, request.getPage() - 1);
        PageRequest pageRequest = PageRequest.of(pageIndex, request.getSize(), sort);

        HighlightFieldParameters fieldParams = HighlightFieldParameters.builder()
                .withPreTags(new String[]{"<em>"})
                .withPostTags(new String[]{"</em>"})
                .withNumberOfFragments(0)
                .build();
        HighlightField highlightField = new HighlightField("name", fieldParams);
        Highlight highlight = new Highlight(List.of(highlightField));
        HighlightQuery highlightQuery = new HighlightQuery(highlight, null);

        NativeQuery query = NativeQuery.builder()
                .withQuery(q -> q.bool(boolBuilder.build()))
                .withPageable(pageRequest)
                .withHighlightQuery(highlightQuery)
                .build();

        SearchHits<ProductDocument> searchHits = elasticsearchOperations.search(query, ProductDocument.class);

        List<SearchResultVO> records = searchHits.getSearchHits().stream()
                .map(this::convertToSearchResultVO)
                .toList();

        return new PageResult<>(
                records,
                searchHits.getTotalHits(),
                (long) (pageIndex + 1),
                (long) request.getSize()
        );
    }

    public List<SuggestVO> suggest(String keyword) {
        if (keyword == null || keyword.isBlank()) {
            return List.of();
        }

        NativeQuery suggestQuery = NativeQuery.builder()
                .withQuery(q -> q
                        .bool(b -> b
                                .filter(f -> f.term(t -> t.field("status").value(1)))
                                .must(m -> m.prefix(p -> p.field("name").value(keyword)))
                        )
                )
                .withPageable(PageRequest.of(0, 10))
                .build();

        SearchHits<ProductDocument> searchHits = elasticsearchOperations.search(suggestQuery, ProductDocument.class);

        List<SuggestVO> suggestions = searchHits.getSearchHits().stream()
                .map(hit -> new SuggestVO(hit.getContent().getName(), hit.getContent().getId()))
                .toList();

        return suggestions;
    }

    private Sort buildSort(String sortField) {
        return switch (sortField) {
            case "priceAsc" -> Sort.by(Sort.Direction.ASC, "price");
            case "priceDesc" -> Sort.by(Sort.Direction.DESC, "price");
            case "saleCountDesc" -> Sort.by(Sort.Direction.DESC, "saleCount");
            default -> Sort.by(Sort.Direction.DESC, "createdAt");
        };
    }

    private SearchResultVO convertToSearchResultVO(SearchHit<ProductDocument> hit) {
        ProductDocument doc = hit.getContent();
        SearchResultVO vo = new SearchResultVO();
        vo.setId(doc.getId());
        vo.setName(doc.getName());
        vo.setDescription(doc.getDescription());
        vo.setCategoryId(doc.getCategoryId());
        vo.setCategoryName(doc.getCategoryName());
        vo.setMainImage(doc.getMainImage());
        vo.setPrice(doc.getPrice());
        vo.setSaleCount(doc.getSaleCount());

        if (hit.getHighlightFields() != null && hit.getHighlightFields().containsKey("name")) {
            List<String> highlightName = hit.getHighlightFields().get("name");
            if (highlightName != null && !highlightName.isEmpty()) {
                vo.setHighlightName(highlightName.get(0));
            }
        }

        return vo;
    }
}
