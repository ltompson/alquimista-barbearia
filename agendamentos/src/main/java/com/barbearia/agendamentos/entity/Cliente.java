
package com.barbearia.agendamentos.entity;

import jakarta.persistence.*;
import com.fasterxml.jackson.annotation.JsonIgnore;
import lombok.Getter;
import lombok.Setter;

import java.time.LocalDateTime;

@Getter
@Setter
@Entity
@Table(name = "clientes")
public class Cliente {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, length = 100)
    private String nome;

    @Column(nullable = false, length = 20)
    private String telefone;

    // Somente o hash do link privado, nunca o token em claro.
    @JsonIgnore
    @Column(name = "fidelidade_token_hash", length = 64)
    private String fidelidadeTokenHash;

    @JsonIgnore
    @Column(name = "fidelidade_token_expira_em")
    private LocalDateTime fidelidadeTokenExpiraEm;

    @Column(name = "criado_em", nullable = false, updatable = false)
    private LocalDateTime criadoEm;

    @PrePersist
    public void prePersist() {
        this.criadoEm = LocalDateTime.now();
    }
}
