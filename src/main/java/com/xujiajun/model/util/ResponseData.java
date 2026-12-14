package com.xujiajun.model.util;

import lombok.Getter;
import lombok.Setter;

@Setter
@Getter
public class ResponseData {

    private Integer code;
    private String message;
    private Object data;

    public ResponseData() {
        this.code = 200;
        this.message = "OK";
    }

    public ResponseData(Object data) {
        this();
        this.data = data;
    }

    public ResponseData(Integer code, String message, Object data) {
        this.code = code;
        this.message = message;
        this.data = data;
    }
}
