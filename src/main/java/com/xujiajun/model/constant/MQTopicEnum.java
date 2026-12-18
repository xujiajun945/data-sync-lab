package com.xujiajun.model.constant;

import lombok.Getter;

@Getter
public enum MQTopicEnum {

    PRODUCT_ES_SYNC("product_es_sync_topic", "product_es_sync_group"),
    CANAL_PRODUCT("canal_product_topic", "canal_product_group"),
    ;

    private final String topic;

    private final String group;

    MQTopicEnum(String topic, String group) {
        this.topic = topic;
        this.group = group;
    }
}
