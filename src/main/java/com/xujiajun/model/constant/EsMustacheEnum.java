package com.xujiajun.model.constant;

import lombok.Getter;

@Getter
public enum EsMustacheEnum {

    PRODUCT_QUERY_V1("product_query_v1", "mall_product"),
    PRODUCT_QUERY_V2("product_search_tpl", "mall_product"),

    ;

    private final String templateName;
    private final String indexName;

    EsMustacheEnum(String templateName, String indexName) {
        this.templateName = templateName;
        this.indexName = indexName;
    }
}
