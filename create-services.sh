#!/bin/bash

# Script to create service scaffolds for all microservices

SERVICES=(
    "user-service:8082:9002"
    "chat-service:8083:9003"
    "knowledge-service:8084:9004"
    "graph-service:8085:9005"
    "system-service:8086:9006"
    "task-service:8087:9007"
    "agent-service:8088:9008"
    "evaluation-service:8089:9009"
    "mindmap-service:8090:9010"
)

for service_info in "${SERVICES[@]}"; do
    IFS=':' read -r SERVICE_NAME HTTP_PORT GRPC_PORT <<< "$service_info"
    SERVICE_PASCAL=$(echo "$SERVICE_NAME" | sed 's/-/ /g' | awk '{for(i=1;i<=NF;i++){$i=toupper(substr($i,1,1)) substr($i,2)}}1' | sed 's/ //g')
    SERVICE_CAMEL=$(echo "$SERVICE_PASCAL" | sed 's/Service$//')
    PACKAGE_NAME=$(echo "$SERVICE_NAME" | sed 's/-//g')
    
    echo "Creating scaffold for $SERVICE_NAME..."
    
    # Create directory structure
    mkdir -p "$SERVICE_NAME/src/main/java/com/yuxi/$PACKAGE_NAME/"{config,controller,grpc,service,repository,entity,dto}
    mkdir -p "$SERVICE_NAME/src/main/resources"
    mkdir -p "$SERVICE_NAME/src/test/java/com/yuxi/$PACKAGE_NAME"
    
    # Create pom.xml
    cat > "$SERVICE_NAME/pom.xml" << EOF
<?xml version="1.0" encoding="UTF-8"?>
<project xmlns="http://maven.apache.org/POM/4.0.0"
         xmlns:xsi="http://www.w3.org/2001/XMLSchema-instance"
         xsi:schemaLocation="http://maven.apache.org/POM/4.0.0 
         http://maven.apache.org/xsd/maven-4.0.0.xsd">
    <modelVersion>4.0.0</modelVersion>

    <parent>
        <groupId>com.yuxi</groupId>
        <artifactId>yuxi-know-parent</artifactId>
        <version>1.0.0-SNAPSHOT</version>
    </parent>

    <artifactId>$SERVICE_NAME</artifactId>
    <packaging>jar</packaging>

    <name>$SERVICE_PASCAL</name>
    <description>$SERVICE_CAMEL Service</description>

    <dependencies>
        <dependency>
            <groupId>com.yuxi</groupId>
            <artifactId>common</artifactId>
        </dependency>
        <dependency>
            <groupId>org.springframework.boot</groupId>
            <artifactId>spring-boot-starter-web</artifactId>
        </dependency>
        <dependency>
            <groupId>org.springframework.boot</groupId>
            <artifactId>spring-boot-starter-data-jpa</artifactId>
        </dependency>
        <dependency>
            <groupId>com.alibaba.cloud</groupId>
            <artifactId>spring-cloud-starter-alibaba-nacos-discovery</artifactId>
        </dependency>
        <dependency>
            <groupId>com.alibaba.cloud</groupId>
            <artifactId>spring-cloud-starter-alibaba-nacos-config</artifactId>
        </dependency>
        <dependency>
            <groupId>net.devh</groupId>
            <artifactId>grpc-spring-boot-starter</artifactId>
        </dependency>
        <dependency>
            <groupId>org.postgresql</groupId>
            <artifactId>postgresql</artifactId>
        </dependency>
        <dependency>
            <groupId>org.projectlombok</groupId>
            <artifactId>lombok</artifactId>
            <scope>provided</scope>
        </dependency>
    </dependencies>

    <build>
        <plugins>
            <plugin>
                <groupId>org.springframework.boot</groupId>
                <artifactId>spring-boot-maven-plugin</artifactId>
            </plugin>
        </plugins>
    </build>
</project>
EOF

    # Create application.yml
    cat > "$SERVICE_NAME/src/main/resources/application.yml" << EOF
spring:
  application:
    name: $SERVICE_NAME
  profiles:
    active: dev

server:
  port: $HTTP_PORT

spring.cloud.nacos:
  discovery:
    server-addr: localhost:8848
    namespace: dev
    group: yuxi-know
  config:
    server-addr: localhost:8848
    namespace: dev
    group: yuxi-know
    file-extension: yaml

grpc:
  server:
    port: $GRPC_PORT

management:
  endpoints:
    web:
      exposure:
        include: health,info,metrics
EOF

    # Create Application class
    cat > "$SERVICE_NAME/src/main/java/com/yuxi/$PACKAGE_NAME/${SERVICE_PASCAL}Application.java" << EOF
package com.yuxi.$PACKAGE_NAME;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.cloud.client.discovery.EnableDiscoveryClient;

@SpringBootApplication(scanBasePackages = {"com.yuxi.$PACKAGE_NAME", "com.yuxi.common"})
@EnableDiscoveryClient
public class ${SERVICE_PASCAL}Application {
    public static void main(String[] args) {
        SpringApplication.run(${SERVICE_PASCAL}Application.class, args);
    }
}
EOF

    echo "✅ $SERVICE_NAME scaffold created"
done

echo "All service scaffolds created successfully!"
