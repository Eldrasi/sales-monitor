package com.monitoring;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.scheduling.annotation.EnableScheduling;

@SpringBootApplication
@EnableScheduling
public class SalesMonitorApplication {
    public static void main(String[] args) {
        SpringApplication.run(SalesMonitorApplication.class, args);
    }
}