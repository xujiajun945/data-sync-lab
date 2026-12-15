package com.xujiajun;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.scheduling.annotation.EnableScheduling;

@EnableScheduling
@SpringBootApplication
public class DataLabApplication {

    public static void main(String[] args) {
        SpringApplication.run(DataLabApplication.class, args);
    }
}
