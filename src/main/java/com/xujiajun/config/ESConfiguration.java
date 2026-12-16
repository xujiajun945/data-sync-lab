package com.xujiajun.config;

import co.elastic.clients.elasticsearch.ElasticsearchClient;
import co.elastic.clients.json.jackson.Jackson3JsonpMapper;
import co.elastic.clients.transport.ElasticsearchTransportConfig;
import co.elastic.clients.transport.TransportUtils;
import com.xujiajun.config.handler.ESConfig;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import tools.jackson.databind.json.JsonMapper;

import javax.net.ssl.SSLContext;
import java.io.IOException;

@Slf4j
@Configuration
public class ESConfiguration {

    @ConfigurationProperties(prefix = "data-sync-lab.elasticsearch")
    @Bean
    public ESConfig esConfig() {
        return new ESConfig();
    }

    @Bean(destroyMethod = "close")
    public ElasticsearchClient esClient(ESConfig esConfig,
                                        JsonMapper jsonMapper) throws IOException {
        SSLContext sslContext = TransportUtils.sslContextFromCaFingerprint(esConfig.getSslContextCaFingerprint());
        ElasticsearchTransportConfig.Builder config = new ElasticsearchTransportConfig.Builder();
        config.sslContext(sslContext);
        config.host(esConfig.getHost());
        config.usernameAndPassword(esConfig.getUsername(), esConfig.getPassword());
        config.jsonMapper(new Jackson3JsonpMapper(jsonMapper));
        ElasticsearchClient esClient = new ElasticsearchClient(config.build());
        log.info("es client start info: {}", esClient.info().version().number());
        return esClient;
    }
}
