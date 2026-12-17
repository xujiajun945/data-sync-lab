package com.xujiajun.config;

import co.elastic.clients.elasticsearch.ElasticsearchClient;
import co.elastic.clients.json.jackson.Jackson3JsonpMapper;
import co.elastic.clients.transport.ElasticsearchTransportConfig;
import co.elastic.clients.transport.TransportUtils;
import com.fasterxml.jackson.annotation.JsonInclude;
import com.xujiajun.config.handler.*;
import com.xujiajun.model.constant.GlobalConstant;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import tools.jackson.databind.DeserializationFeature;
import tools.jackson.databind.EnumNamingStrategies;
import tools.jackson.databind.EnumNamingStrategy;
import tools.jackson.databind.PropertyNamingStrategies;
import tools.jackson.databind.json.JsonMapper;
import tools.jackson.databind.module.SimpleModule;

import javax.net.ssl.SSLContext;
import java.io.IOException;
import java.math.BigDecimal;
import java.text.SimpleDateFormat;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.TimeZone;

@Slf4j
@Configuration
public class ESConfiguration {

    @ConfigurationProperties(prefix = "data-sync-lab.elasticsearch")
    @Bean
    public ESConfig esConfig() {
        return new ESConfig();
    }

    @Bean(destroyMethod = "close")
    public ElasticsearchClient esClient(ESConfig esConfig) throws IOException {
        SSLContext sslContext = TransportUtils.sslContextFromCaFingerprint(esConfig.getSslContextCaFingerprint());
        ElasticsearchTransportConfig.Builder config = new ElasticsearchTransportConfig.Builder();
        config.sslContext(sslContext);
        config.host(esConfig.getHost());
        config.usernameAndPassword(esConfig.getUsername(), esConfig.getPassword());

        SimpleModule module = new SimpleModule();
        module.addSerializer(LocalDate.class, new LocalDateSerializer());
        module.addDeserializer(LocalDate.class, new LocalDateDeserializer());
        module.addSerializer(LocalDateTime.class, new LocalDateTimeSerializer());
        module.addDeserializer(LocalDateTime.class, new LocalDateTimeDeserializer());
        JsonMapper esJsonMapper = JsonMapper.builder()
                .defaultTimeZone(TimeZone.getDefault())
                .defaultDateFormat(new SimpleDateFormat(GlobalConstant.DEFAULT_TIME_PATTERN))
                .changeDefaultPropertyInclusion(value -> JsonInclude.Value.ALL_NON_NULL)
                // es use snake_case
                .propertyNamingStrategy(PropertyNamingStrategies.SNAKE_CASE)
                .disable(DeserializationFeature.FAIL_ON_UNKNOWN_PROPERTIES)
                .addModule(module)
                .build();

        config.jsonMapper(new Jackson3JsonpMapper(esJsonMapper));
        ElasticsearchClient esClient = new ElasticsearchClient(config.build());
        log.info("es client start info: {}", esClient.info().version().number());
        return esClient;
    }
}
