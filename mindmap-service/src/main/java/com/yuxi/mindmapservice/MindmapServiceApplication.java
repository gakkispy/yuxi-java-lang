package com.yuxi.mindmapservice;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.cloud.client.discovery.EnableDiscoveryClient;

@SpringBootApplication(scanBasePackages = {"com.yuxi.mindmapservice", "com.yuxi.common"})
@EnableDiscoveryClient
public class MindmapServiceApplication {
    public static void main(String[] args) {
        SpringApplication.run(MindmapServiceApplication.class, args);
    }
}
