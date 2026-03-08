package com.yuxi.agentservice.config;

import javax.sql.DataSource;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.datasource.DriverManagerDataSource;

@Configuration
public class ReporterSqlJdbcConfig {

    @Bean
    @ConditionalOnMissingBean(DataSource.class)
    DataSource reporterSqlDataSource(
            @Value("${spring.datasource.url:${JDBC_URL:jdbc:postgresql://localhost:5432/yuxi_know?currentSchema=agent_schema}}") String url,
            @Value("${spring.datasource.username:${DB_USERNAME:postgres}}") String username,
            @Value("${spring.datasource.password:${DB_PASSWORD:postgres}}") String password,
            @Value("${spring.datasource.driver-class-name:org.postgresql.Driver}") String driverClassName) {
        DriverManagerDataSource dataSource = new DriverManagerDataSource();
        dataSource.setDriverClassName(driverClassName);
        dataSource.setUrl(url);
        dataSource.setUsername(username);
        dataSource.setPassword(password);
        return dataSource;
    }

    @Bean
    @ConditionalOnMissingBean(JdbcTemplate.class)
    JdbcTemplate jdbcTemplate(DataSource dataSource) {
        return new JdbcTemplate(dataSource);
    }
}
