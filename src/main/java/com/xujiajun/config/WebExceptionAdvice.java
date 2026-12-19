package com.xujiajun.config;

import com.xujiajun.model.util.ResponseData;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestControllerAdvice;

@Slf4j
@RestControllerAdvice
public class WebExceptionAdvice {

    @ResponseStatus(HttpStatus.BAD_REQUEST)
    @ExceptionHandler(IllegalArgumentException.class)
    public ResponseData illegalArgumentExceptionHandler(IllegalArgumentException e) {
        log.warn("Invalid request parameter: {}", e.getMessage());
        return new ResponseData(HttpStatus.BAD_REQUEST.value(), e.getMessage(), null);
    }

    @ResponseStatus(HttpStatus.CONFLICT)
    @ExceptionHandler(IllegalStateException.class)
    public ResponseData illegalStateExceptionHandler(IllegalStateException e) {
        log.warn("Request conflict: {}", e.getMessage());
        return new ResponseData(HttpStatus.CONFLICT.value(), e.getMessage(), null);
    }

    @ResponseStatus(HttpStatus.INTERNAL_SERVER_ERROR)
    @ExceptionHandler(Exception.class)
    public ResponseData exceptionHandler(Exception e) {
        log.error("Unhandled server exception", e);
        return new ResponseData(HttpStatus.INTERNAL_SERVER_ERROR.value(), e.getMessage(), null);
    }
}
