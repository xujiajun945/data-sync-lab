package com.xujiajun.model.constant;

import lombok.Getter;

@Getter
public enum SyncOutboxStatusEnum {

    NEW("NEW"),
    PENDING("PENDING"),
    SENT("SENT"),
    FAILED("FAILED"),
    DEAD("DEAD")
    ;

    private final String status;

    SyncOutboxStatusEnum(String status) {
        this.status = status;
    }
}
