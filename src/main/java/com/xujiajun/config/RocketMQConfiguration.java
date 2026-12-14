package com.xujiajun.config;

import com.xujiajun.config.handler.RocketMQConfig;
import org.apache.rocketmq.client.apis.ClientConfiguration;
import org.apache.rocketmq.client.apis.ClientException;
import org.apache.rocketmq.client.apis.ClientServiceProvider;
import org.apache.rocketmq.client.apis.producer.Producer;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class RocketMQConfiguration {

    @ConfigurationProperties(prefix = "data-sync-lab.rocketmq")
    @Bean
    public RocketMQConfig rocketMQConfig() {
        return new RocketMQConfig();
    }

    @Bean
    public ClientServiceProvider serviceProvider() {
        return ClientServiceProvider.loadService();
    }

    @Bean
    public ClientConfiguration clientConfiguration(RocketMQConfig config) {
        return ClientConfiguration.newBuilder()
                .setEndpoints(config.getEndpoints())
                .setRequestTimeout(config.getRequestTimeout())
                .build();
    }

    @Bean(destroyMethod = "close")
    public Producer mqProducer(ClientServiceProvider serviceProvider,
                               ClientConfiguration configuration) throws ClientException {
        return serviceProvider.newProducerBuilder()
                .setClientConfiguration(configuration)
                .build();
    }

}
