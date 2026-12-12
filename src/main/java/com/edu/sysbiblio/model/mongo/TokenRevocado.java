package com.edu.sysbiblio.model.mongo;

import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.springframework.data.annotation.Id;
import org.springframework.data.mongodb.core.index.Indexed;
import org.springframework.data.mongodb.core.mapping.Document;

import java.time.LocalDateTime;

@Document(collection = "tokens_revocados")
@Getter
@Setter
@NoArgsConstructor
public class TokenRevocado {

    @Id
    private String id;

    @Indexed(unique = true)
    private String token;

    private LocalDateTime fechaExpiracion;

    public TokenRevocado(String token, LocalDateTime fechaExpiracion) {
        this.token = token;
        this.fechaExpiracion = fechaExpiracion;
    }
}
