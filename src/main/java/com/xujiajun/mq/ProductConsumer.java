package com.xujiajun.mq;

import jakarta.annotation.PostConstruct;
import jakarta.annotation.PreDestroy;
import org.apache.rocketmq.client.apis.ClientConfiguration;
import org.apache.rocketmq.client.apis.ClientException;
import org.apache.rocketmq.client.apis.ClientServiceProvider;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;

@Component
public class ProductConsumer {

    @Autowired
    private ClientServiceProvider serviceProvider;

    @Autowired
    private ClientConfiguration configuration;

    @PostConstruct
    public void consumer() {
        try {
            serviceProvider.newPushConsumerBuilder()
                    .setClientConfiguration(configuration)
                    .build();
        } catch (ClientException e) {
            throw new RuntimeException(e);
        }
    }

    @PreDestroy
    public void destroy() {

    }
}
