package com.xujiajun.config;

import co.elastic.clients.elasticsearch.ElasticsearchClient;
import co.elastic.clients.transport.ElasticsearchTransportConfig;
import co.elastic.clients.transport.TransportUtils;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import javax.net.ssl.SSLContext;

@Configuration
public class ESConfiguration {

    @Bean(destroyMethod = "close")
    public ElasticsearchClient esClient() {
        SSLContext insecureSSLContext = TransportUtils.insecureSSLContext();
        ElasticsearchTransportConfig.Builder config = new ElasticsearchTransportConfig.Builder();
        config.sslContext(insecureSSLContext);
        config.host("https://192.168.184.129:9200");
        config.usernameAndPassword("elastic", "elastic");
        ElasticsearchClient esClient = new ElasticsearchClient(config.build());
        return esClient;
    }
}
