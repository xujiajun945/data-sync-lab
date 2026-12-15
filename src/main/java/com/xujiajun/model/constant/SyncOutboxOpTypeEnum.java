package com.xujiajun.model.constant;

import lombok.Getter;

@Getter
public enum SyncOutboxOpTypeEnum {

    UPSERT("UPSERT"),
    DELETE("DELETE")
    ;

    private final String opType;

    SyncOutboxOpTypeEnum(String opType) {
        this.opType = opType;
    }
}
