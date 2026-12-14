package com.xujiajun.config.handler;

import com.xujiajun.model.constant.GlobalConstant;
import tools.jackson.core.JacksonException;
import tools.jackson.core.JsonParser;
import tools.jackson.databind.DeserializationContext;
import tools.jackson.databind.ValueDeserializer;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;

public class LocalDateTimeDeserializer extends ValueDeserializer<LocalDateTime> {

    private static final DateTimeFormatter FORMATTER = DateTimeFormatter.ofPattern(GlobalConstant.DEFAULT_TIME_PATTERN);

    @Override
    public LocalDateTime deserialize(JsonParser p, DeserializationContext ctxt) throws JacksonException {
        String valueAsString = p.getValueAsString();
        return LocalDateTime.parse(valueAsString, FORMATTER);
    }
}
