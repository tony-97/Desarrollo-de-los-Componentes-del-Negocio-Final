package com.edu.sysbiblio.config;

import jakarta.persistence.EntityManagerFactory;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Primary;
import org.springframework.data.jpa.repository.config.EnableJpaRepositories;
import org.springframework.orm.jpa.JpaTransactionManager;
import org.springframework.transaction.annotation.EnableTransactionManagement;

@Configuration
@EnableTransactionManagement
@EnableJpaRepositories(
        basePackages = "com.edu.sysbiblio.repository.jpa",
        entityManagerFactoryRef = "entityManagerFactory",
        transactionManagerRef = "mysqlTransactionManager")
public class DataJpaConfig {

    @Bean(name = "mysqlTransactionManager")
    @Primary
    public JpaTransactionManager mysqlTransactionManager(EntityManagerFactory entityManagerFactory) {
        return new JpaTransactionManager(entityManagerFactory);
    }
}
