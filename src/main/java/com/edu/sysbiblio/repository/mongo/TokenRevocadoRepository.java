package com.edu.sysbiblio.repository.mongo;

import com.edu.sysbiblio.model.mongo.TokenRevocado;
import org.springframework.data.mongodb.repository.MongoRepository;

public interface TokenRevocadoRepository extends MongoRepository<TokenRevocado, String> {

    boolean existsByToken(String token);
}
