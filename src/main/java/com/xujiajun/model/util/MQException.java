package com.xujiajun.model.util;

import lombok.Getter;
import lombok.Setter;

@Setter
@Getter
public class MQException extends RuntimeException {

    private String code;
    private String message;

    public MQException(String code, String message) {
        this.code = code;
        this.message = message;
    }

    public MQException(String code, String message, Throwable cause) {
        super(cause);
        this.code = code;
        this.message = message;
    }

    public MQException(String message) {
        this.message = message;
    }

    public MQException(String message, Throwable cause) {
        super(cause);
        this.message = message;
    }
}
