package com.xujiajun.manager;

import co.elastic.clients.elasticsearch.ElasticsearchClient;
import co.elastic.clients.elasticsearch._types.Result;
import co.elastic.clients.elasticsearch._types.VersionType;
import co.elastic.clients.elasticsearch.core.*;
import co.elastic.clients.elasticsearch.core.bulk.BulkResponseItem;
import co.elastic.clients.elasticsearch.core.get.GetResult;
import co.elastic.clients.elasticsearch.core.mget.MultiGetResponseItem;
import co.elastic.clients.elasticsearch.core.search.Hit;
import co.elastic.clients.json.JsonData;
import com.xujiajun.model.Product;
import com.xujiajun.model.constant.EsIndexEnum;
import com.xujiajun.model.constant.EsMustacheEnum;
import com.xujiajun.model.doc.ProductDoc;
import com.xujiajun.model.dto.ProductQuery;
import com.xujiajun.model.util.EsBatchResult;
import lombok.extern.slf4j.Slf4j;
import org.jspecify.annotations.NonNull;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;

import java.io.IOException;
import java.math.BigDecimal;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

@Slf4j
@Component
public class EsManager {

    @Autowired
    private ElasticsearchClient esClient;

    public void deleteProduct(Long productId) throws IOException {
        if (productId == null || productId <= 0) {
            throw new IllegalArgumentException("productId is null or invalid");
        }
        DeleteResponse response = esClient.delete(builder -> builder
                .index(EsIndexEnum.PRODUCT.getIndex())
                .id(String.valueOf(productId))
        );
        Result result = response.result();
        String s = result.jsonValue();
        log.info(s);
    }

    public EsBatchResult batchDelete(List<Long> productIds) throws IOException {
        if (productIds == null || productIds.isEmpty()) {
            throw new IllegalArgumentException("productIds is null or empty");
        }
        BulkRequest.Builder builder = new BulkRequest.Builder();
        for (Long id : productIds) {
            builder.operations(op -> op
                    .delete(del -> del
                            .index(EsIndexEnum.PRODUCT.getIndex())
                            .id(String.valueOf(id))
                    )
            );
        }
        BulkResponse bulkResponse = esClient.bulk(builder.build());
        int successCount = 0;
        int failCount = 0;
        int conflictCount = 0;
        if (bulkResponse.errors()) {
            log.error("Bulk delete has failed item!");
            for (BulkResponseItem item : bulkResponse.items()) {
                if (item.error() == null) {
                    successCount++;
                } else if (item.status() == 409) {
                    log.error("Bulk delete has conflict item! id: {}", item.id());
                    conflictCount++;
                } else {
                    failCount++;
                    log.error("Bulk delete has failed item! id: {} status: {}, error: {}",
                            item.id(), item.status(), item.error().reason());
                }
            }
        } else {
            successCount = bulkResponse.items().size();
        }
        return new EsBatchResult(productIds.size(), successCount, failCount, conflictCount);
    }

    public void updateProduct(Product product) throws IOException {
        if (product == null) {
            throw new IllegalArgumentException("product is null");
        }
        ProductDoc productDoc = transport(product);
        IndexResponse indexResponse = esClient.index(builder -> builder
                .index(EsIndexEnum.PRODUCT.getIndex())
                .id(String.valueOf(productDoc.getId()))
                .version(productDoc.getVersion())
                .versionType(VersionType.External)
                .document(productDoc)
        );
        Result result = indexResponse.result();
        String s = result.jsonValue();
        log.info(s);
    }

    public EsBatchResult batchUpdate(List<ProductDoc> productDocs) throws IOException {
        if (productDocs == null || productDocs.isEmpty()) {
            throw new IllegalArgumentException("productDocs is null or empty");
        }
        BulkRequest.Builder builder = createBuilder(productDocs);
        BulkResponse bulkResponse = esClient.bulk(builder.build());
        // 检查更新结果
        int successCount = 0;
        int failCount = 0;
        int conflictCount = 0;
        if (bulkResponse.errors()) {
            log.error("Bulk update has failed item!");
            for (BulkResponseItem item : bulkResponse.items()) {
                if (item.error() == null) {
                    successCount++;
                } else if (item.status() == 409) {
                    log.error("Bulk update has conflict item! id: {}", item.id());
                    conflictCount++;
                } else {
                    failCount++;
                    log.error("Bulk update has failed item! id: {} status: {}, error: {}",
                            item.id(), item.status(), item.error().reason());
                }
            }
        } else {
            successCount = bulkResponse.items().size();
        }
        return new EsBatchResult(productDocs.size(), successCount, failCount, conflictCount);
    }

    public Map<Long, Long> queryByIds(List<Long> ids) throws IOException {
        if (ids == null || ids.isEmpty()) {
            throw new IllegalArgumentException("ids is null or empty");
        }
        List<String> esIds = ids.stream().map(String::valueOf).toList();
        MgetResponse<ProductDoc> mgetResponse = esClient.mget(builder -> builder
                        .index(EsIndexEnum.PRODUCT.getIndex())
                        .ids(esIds)
                        // 不拉取文档内容只拿元数据
                        .source(s -> s.fetch(false))
                , ProductDoc.class);
        // 解析成 Map<productId, esVersion>（ES 里不存在的 ID 不会放进 map）
        Map<Long, Long> esVersionMap = new HashMap<>();
        for (MultiGetResponseItem<ProductDoc> item : mgetResponse.docs()) {
            if (item.isFailure()) {
                log.error("Failed to get document with id: {}", item.failure().id());
                continue;
            }
            GetResult<ProductDoc> result = item.result();
            if (result.found()) {
                esVersionMap.put(Long.valueOf(result.id()), result.version());
            }
        }
        return esVersionMap;
    }

    public List<ProductDoc> queryByParam(ProductQuery queryParam, EsMustacheEnum mustacheEnum) throws IOException {
        if (queryParam == null) {
            throw new IllegalArgumentException("queryParam is null");
        }
        Map<String, JsonData> params = new HashMap<>();
        String keyword = queryParam.getKeyword();
        if (StringUtils.hasText(keyword)) {
            params.put("keyword", JsonData.of(keyword));
        }
        String brand = queryParam.getBrand();
        if (StringUtils.hasText(brand)) {
            params.put("brand", JsonData.of(brand));
        }
        BigDecimal minPrice = queryParam.getMinPrice();
        if (minPrice != null) {
            params.put("minPrice", JsonData.of(minPrice));
        }
        BigDecimal maxPrice = queryParam.getMaxPrice();
        if (maxPrice != null) {
            params.put("maxPrice", JsonData.of(maxPrice));
        }
        Integer size = queryParam.getSize();
        if (size != null && size > 0) {
            params.put("size", JsonData.of(size));
        }
        // 从mustache模板中查询
        SearchTemplateResponse<ProductDoc> productQuery = esClient.searchTemplate(builder -> builder
                        .index(mustacheEnum.getIndexName())
                        .id(mustacheEnum.getTemplateName())
                        .params(params),
                ProductDoc.class
        );
        return productQuery.hits().hits()
                .stream()
                .map(Hit::source)
                .filter(Objects::nonNull)
                .toList();
    }

    private static BulkRequest.@NonNull Builder createBuilder(List<ProductDoc> productDocs) {
        BulkRequest.Builder builder = new BulkRequest.Builder();
        for (ProductDoc productDoc : productDocs) {
            builder.operations(op -> op
                    .index(update -> update
                            .index(EsIndexEnum.PRODUCT.getIndex())
                            .id(String.valueOf(productDoc.getId()))
                            .version(productDoc.getVersion())
                            .versionType(VersionType.External)
                            .document(productDoc)
                    )
            );
        }
        return builder;
    }

    public ProductDoc transport(Product product) {
        ProductDoc doc = new ProductDoc();
        doc.setId(product.getId());
        doc.setTitle(product.getTitle());
        doc.setBrand(product.getBrand());
        doc.setCategory(product.getCategory());
        doc.setPrice(product.getPrice());
        doc.setSales(product.getSales());
        doc.setStatus(product.getStatus());
        doc.setVersion(product.getVersion());
        doc.setCreateTime(product.getCreateTime());
        doc.setUpdateTime(product.getUpdateTime());
        return doc;
    }

}
