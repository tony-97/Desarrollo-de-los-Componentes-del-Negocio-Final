package com.edu.sysbiblio.config;

import org.springframework.context.annotation.Configuration;
import org.springframework.data.mongodb.repository.config.EnableMongoRepositories;

@Configuration
@EnableMongoRepositories(
        basePackages = "com.edu.sysbiblio.repository.mongo",
        mongoTemplateRef = "mongoTemplate")
public class DataMongoConfig {
}
