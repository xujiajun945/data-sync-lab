package com.xujiajun.manager;

import co.elastic.clients.elasticsearch.ElasticsearchClient;
import co.elastic.clients.elasticsearch._types.Result;
import co.elastic.clients.elasticsearch._types.VersionType;
import co.elastic.clients.elasticsearch.core.DeleteResponse;
import co.elastic.clients.elasticsearch.core.IndexResponse;
import com.xujiajun.model.Product;
import com.xujiajun.model.doc.ProductDoc;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;

import java.io.IOException;

@Slf4j
@Component
public class EsManager {

    @Autowired
    private ElasticsearchClient esClient;

    public void deleteProduct(Long productId) throws IOException {
        DeleteResponse response = esClient.delete(builder -> builder
                .index("mall_product")
                .id(String.valueOf(productId))
        );
        Result result = response.result();
        String s = result.jsonValue();
        log.info(s);
    }

    public void updateProduct(Product product) throws IOException {
        ProductDoc productDoc = transport(product);
        IndexResponse indexResponse = esClient.index(builder -> builder
                .index("mall_product")
                .id(String.valueOf(productDoc.getId()))
                .version(productDoc.getVersion())
                .versionType(VersionType.External)
                .document(productDoc)
        );
        Result result = indexResponse.result();
        String s = result.jsonValue();
        log.info(s);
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
