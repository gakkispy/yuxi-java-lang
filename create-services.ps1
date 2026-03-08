# PowerShell script to create service scaffolds

$services = @(
    @{Name="user-service"; HttpPort=8082; GrpcPort=9002},
    @{Name="chat-service"; HttpPort=8083; GrpcPort=9003},
    @{Name="knowledge-service"; HttpPort=8084; GrpcPort=9004},
    @{Name="graph-service"; HttpPort=8085; GrpcPort=9005},
    @{Name="system-service"; HttpPort=8086; GrpcPort=9006},
    @{Name="task-service"; HttpPort=8087; GrpcPort=9007},
    @{Name="agent-service"; HttpPort=8088; GrpcPort=9008},
    @{Name="evaluation-service"; HttpPort=8089; GrpcPort=9009},
    @{Name="mindmap-service"; HttpPort=8090; GrpcPort=9010}
)

foreach ($service in $services) {
    $serviceName = $service.Name
    $httpPort = $service.HttpPort
    $grpcPort = $service.GrpcPort
    
    # Convert service-name to ServiceName (Pascal case)
    $servicePascal = (Get-Culture).TextInfo.ToTitleCase($serviceName.Replace("-", " ")).Replace(" ", "")
    $serviceCamel = $servicePascal.Replace("Service", "")
    $packageName = $serviceName.Replace("-", "")
    
    Write-Host "Creating scaffold for $serviceName..." -ForegroundColor Green
    
    # Create directory structure
    $dirs = @(
        "$serviceName/src/main/java/com/yuxi/$packageName/config",
        "$serviceName/src/main/java/com/yuxi/$packageName/controller",
        "$serviceName/src/main/java/com/yuxi/$packageName/grpc",
        "$serviceName/src/main/java/com/yuxi/$packageName/service",
        "$serviceName/src/main/java/com/yuxi/$packageName/repository",
        "$serviceName/src/main/java/com/yuxi/$packageName/entity",
        "$serviceName/src/main/java/com/yuxi/$packageName/dto",
        "$serviceName/src/main/resources",
        "$serviceName/src/test/java/com/yuxi/$packageName"
    )
    
    foreach ($dir in $dirs) {
        New-Item -ItemType Directory -Path $dir -Force | Out-Null
    }
    
    # Create pom.xml
    $pomContent = @"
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

    <artifactId>$serviceName</artifactId>
    <packaging>jar</packaging>

    <name>$servicePascal</name>
    <description>$serviceCamel Service</description>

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
"@
    Set-Content -Path "$serviceName/pom.xml" -Value $pomContent

    # Create application.yml
    $appYml = @"
spring:
  application:
    name: $serviceName
  profiles:
    active: dev

server:
  port: $httpPort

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
    port: $grpcPort

management:
  endpoints:
    web:
      exposure:
        include: health,info,metrics
"@
    Set-Content -Path "$serviceName/src/main/resources/application.yml" -Value $appYml

    # Create Application class
    $appClass = @"
package com.yuxi.$packageName;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.cloud.client.discovery.EnableDiscoveryClient;

@SpringBootApplication(scanBasePackages = {"com.yuxi.$packageName", "com.yuxi.common"})
@EnableDiscoveryClient
public class ${servicePascal}Application {
    public static void main(String[] args) {
        SpringApplication.run(${servicePascal}Application.class, args);
    }
}
"@
    Set-Content -Path "$serviceName/src/main/java/com/yuxi/$packageName/${servicePascal}Application.java" -Value $appClass

    Write-Host "✅ $serviceName scaffold created" -ForegroundColor Cyan
}

Write-Host "`nAll service scaffolds created successfully!" -ForegroundColor Green
