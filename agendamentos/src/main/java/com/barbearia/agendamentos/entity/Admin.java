package com.barbearia.agendamentos.entity;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.Setter;
import lombok.ToString;

import java.time.LocalDateTime;

@Getter
@Setter
@ToString(exclude = {"senha", "codigoRecuperacaoHash"})
@Entity
@Table(name = "admins")
public class Admin {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, length = 100)
    private String nome;

    @Column(name = "barbeiro_id")
    private Long barbeiroId;

    @Column(nullable = false, length = 50, unique = true)
    private String usuario;

    @Column(nullable = false, length = 255)
    private String senha;

    @Column(name = "codigo_recuperacao_hash", length = 64)
    private String codigoRecuperacaoHash;

    @Column(nullable = false)
    private Boolean ativo = true;

    // ADMIN = acesso total | FUNCIONARIO = acesso limitado
    @Column(nullable = false, length = 20)
    private String role = "FUNCIONARIO";

    @Column(name = "criado_em", nullable = false, updatable = false)
    private LocalDateTime criadoEm;

    @PrePersist
    public void prePersist() {
        this.criadoEm = LocalDateTime.now();
    }
}