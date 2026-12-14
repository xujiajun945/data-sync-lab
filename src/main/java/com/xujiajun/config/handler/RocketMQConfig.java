package com.xujiajun.config.handler;

import lombok.Getter;
import lombok.Setter;
import org.springframework.boot.convert.DurationUnit;

import java.time.Duration;
import java.time.temporal.ChronoUnit;

@Setter
@Getter
public class RocketMQConfig {

    private String endpoints;

    @DurationUnit(ChronoUnit.SECONDS)
    private Duration requestTimeout;
}
