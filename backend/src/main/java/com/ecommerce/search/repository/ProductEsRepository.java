package com.ecommerce.search.repository;

import com.ecommerce.search.document.ProductDocument;
import org.springframework.data.elasticsearch.repository.ElasticsearchRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface ProductEsRepository extends ElasticsearchRepository<ProductDocument, Long> {

    List<ProductDocument> findByCategoryId(Long categoryId);

    List<ProductDocument> findByCategoryIdAndPriceBetween(Long categoryId, Double minPrice, Double maxPrice);

    List<ProductDocument> findByNameOrDescription(String name, String description);

    List<ProductDocument> findByStatus(Integer status);
}
