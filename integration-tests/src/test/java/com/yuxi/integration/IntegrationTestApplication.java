package com.yuxi.integration;

import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.autoconfigure.jdbc.DataSourceAutoConfiguration;
import org.springframework.boot.autoconfigure.orm.jpa.HibernateJpaAutoConfiguration;

@SpringBootApplication(
	scanBasePackages = "com.yuxi",
	exclude = {
		DataSourceAutoConfiguration.class,
		HibernateJpaAutoConfiguration.class
	})
public class IntegrationTestApplication {
}
