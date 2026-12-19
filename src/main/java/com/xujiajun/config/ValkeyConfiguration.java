package com.xujiajun.config;

import com.fasterxml.jackson.annotation.JsonInclude;
import com.xujiajun.config.handler.LocalDateDeserializer;
import com.xujiajun.config.handler.LocalDateSerializer;
import com.xujiajun.config.handler.LocalDateTimeDeserializer;
import com.xujiajun.config.handler.LocalDateTimeSerializer;
import com.xujiajun.model.constant.GlobalConstant;
import io.valkey.springframework.data.valkey.connection.ValkeyConnectionCommands;
import io.valkey.springframework.data.valkey.connection.lettuce.LettuceConnectionFactory;
import io.valkey.springframework.data.valkey.core.ValkeyTemplate;
import io.valkey.springframework.data.valkey.serializer.JacksonJsonValkeySerializer;
import io.valkey.springframework.data.valkey.serializer.StringValkeySerializer;
import lombok.extern.slf4j.Slf4j;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import tools.jackson.databind.DeserializationFeature;
import tools.jackson.databind.PropertyNamingStrategies;
import tools.jackson.databind.json.JsonMapper;
import tools.jackson.databind.module.SimpleModule;

import java.text.SimpleDateFormat;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.TimeZone;

@Slf4j
@Configuration
public class ValkeyConfiguration {

    @Bean
    public ValkeyTemplate<String, Object> valkeyTemplate(LettuceConnectionFactory lettuceConnectionFactory) {
        ValkeyTemplate<String, Object> template = new ValkeyTemplate<>();

        template.setConnectionFactory(lettuceConnectionFactory);

        StringValkeySerializer stringValkeySerializer = new StringValkeySerializer();
        template.setStringSerializer(stringValkeySerializer);
        template.setKeySerializer(stringValkeySerializer);

        SimpleModule module = new SimpleModule();
        module.addSerializer(LocalDate.class, new LocalDateSerializer());
        module.addDeserializer(LocalDate.class, new LocalDateDeserializer());
        module.addSerializer(LocalDateTime.class, new LocalDateTimeSerializer());
        module.addDeserializer(LocalDateTime.class, new LocalDateTimeDeserializer());
        JsonMapper jsonMapper =  JsonMapper.builder()
                .defaultTimeZone(TimeZone.getDefault())
                .defaultDateFormat(new SimpleDateFormat(GlobalConstant.DEFAULT_TIME_PATTERN))
                .changeDefaultPropertyInclusion(value -> JsonInclude.Value.ALL_NON_NULL)
                .propertyNamingStrategy(PropertyNamingStrategies.SNAKE_CASE)
                .disable(DeserializationFeature.FAIL_ON_UNKNOWN_PROPERTIES)
                .addModule(module)
                .build();

        JacksonJsonValkeySerializer<Object> valueSerializer = new JacksonJsonValkeySerializer<>(jsonMapper, Object.class);
        template.setValueSerializer(valueSerializer);
        template.setHashKeySerializer(stringValkeySerializer);
        template.setHashValueSerializer(stringValkeySerializer);

        template.afterPropertiesSet();
        log.info("valkey start info: {}", template.execute(ValkeyConnectionCommands::ping));
        return template;
    }
}
