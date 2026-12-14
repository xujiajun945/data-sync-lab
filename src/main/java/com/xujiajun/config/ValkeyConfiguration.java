package com.xujiajun.config;

import com.fasterxml.jackson.annotation.JsonInclude;
import com.xujiajun.config.handler.LocalDateDeserializer;
import com.xujiajun.config.handler.LocalDateSerializer;
import com.xujiajun.config.handler.LocalDateTimeDeserializer;
import com.xujiajun.config.handler.LocalDateTimeSerializer;
import io.valkey.springframework.data.valkey.connection.lettuce.LettuceConnectionFactory;
import io.valkey.springframework.data.valkey.core.ValkeyTemplate;
import io.valkey.springframework.data.valkey.serializer.JacksonJsonValkeySerializer;
import io.valkey.springframework.data.valkey.serializer.StringValkeySerializer;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import tools.jackson.databind.DeserializationFeature;
import tools.jackson.databind.json.JsonMapper;
import tools.jackson.databind.module.SimpleModule;

import java.text.SimpleDateFormat;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.TimeZone;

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
                .defaultDateFormat(new SimpleDateFormat("yyyy-MM-dd HH:mm:ss"))
                .changeDefaultPropertyInclusion(value -> JsonInclude.Value.ALL_NON_NULL)
                .disable(DeserializationFeature.FAIL_ON_UNKNOWN_PROPERTIES)
                .addModule(module)
                .build();

        JacksonJsonValkeySerializer<Object> valueSerializer = new JacksonJsonValkeySerializer<>(jsonMapper, Object.class);
        template.setValueSerializer(valueSerializer);
        template.setHashKeySerializer(stringValkeySerializer);
        template.setHashValueSerializer(stringValkeySerializer);

        template.afterPropertiesSet();
        return template;
    }
}
