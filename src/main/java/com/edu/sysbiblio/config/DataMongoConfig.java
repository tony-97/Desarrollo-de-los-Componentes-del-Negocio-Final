package com.edu.sysbiblio.config;

import com.edu.sysbiblio.model.mongo.TokenRevocado;
import org.springframework.context.ApplicationListener;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.event.ContextRefreshedEvent;
import org.springframework.data.domain.Sort;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.index.Index;
import org.springframework.data.mongodb.repository.config.EnableMongoRepositories;

import java.util.concurrent.TimeUnit;

@Configuration
@EnableMongoRepositories(
        basePackages = "com.edu.sysbiblio.repository.mongo",
        mongoTemplateRef = "mongoTemplate")
public class DataMongoConfig {

    // shortcut: explicit ensureIndex because auto-index-creation is off by default, upgrade to Mongock/migrations when index count grows
    // ContextRefreshedEvent (not ApplicationRunner) so indexes are ensured in @SpringBootTest contexts too
    @Bean
    public ApplicationListener<ContextRefreshedEvent> tokenRevocadoIndexes(MongoTemplate mongoTemplate) {
        return event -> {
            mongoTemplate.indexOps(TokenRevocado.class)
                    .ensureIndex(new Index().on("token", Sort.Direction.ASC).unique());
            mongoTemplate.indexOps(TokenRevocado.class)
                    .ensureIndex(new Index().on("fechaExpiracion", Sort.Direction.ASC).expire(0, TimeUnit.SECONDS));
        };
    }
}
