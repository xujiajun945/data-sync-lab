package com.xujiajun.model.constant;

import lombok.Getter;

@Getter
public enum EsIndexEnum {

    PRODUCT("mall_product");

    private final String index;

    EsIndexEnum(String index) {
        this.index = index;
    }
}
