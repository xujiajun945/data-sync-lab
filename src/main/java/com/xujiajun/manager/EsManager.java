package com.xujiajun.manager;

import co.elastic.clients.elasticsearch.ElasticsearchClient;
import co.elastic.clients.elasticsearch._types.Result;
import co.elastic.clients.elasticsearch._types.VersionType;
import co.elastic.clients.elasticsearch.core.DeleteResponse;
import co.elastic.clients.elasticsearch.core.IndexResponse;
import com.xujiajun.model.ProductEsDoc;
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

    public void updateProduct(ProductEsDoc esDoc) throws IOException {
        IndexResponse indexResponse = esClient.index(builder -> builder
                .index("mall_product")
                .id(String.valueOf(esDoc.getId()))
                .version(esDoc.getVersion())
                .versionType(VersionType.External)
                .document(esDoc)
        );
        Result result = indexResponse.result();
        String s = result.jsonValue();
        log.info(s);
    }
}
