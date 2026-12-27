
package com.barbearia.agendamentos.entity;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.Setter;

import java.time.LocalDateTime;

@Getter
@Setter
@Entity
@Table(name = "agendamentos")
public class Agendamento {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "cliente_id", nullable = false)
    private Cliente cliente;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "barbeiro_id", nullable = false)
    private Barbeiro barbeiro;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "servico_id", nullable = false)
    private Servico servico;

    @Column(name = "data_hora", nullable = false)
    private LocalDateTime dataHora;

    @Column(name = "duracao_minutos", nullable = false)
    private Integer duracaoMinutos;

    @Column(name = "frequencia_retorno_dias")
    private Integer frequenciaRetornoDias;

    @Column(name = "retorno_tentativa_em", insertable = false, updatable = false)
    private LocalDateTime retornoTentativaEm;

    @Column(name = "retorno_notificado_em", insertable = false, updatable = false)
    private LocalDateTime retornoNotificadoEm;

    @Column(nullable = false, length = 20)
    private String status = "PENDENTE";

    @Column(name = "comparecimento", nullable = false, length = 20)
    private String comparecimento = "PENDENTE";

    @Column(name = "resgate_fidelidade", nullable = false)
    private boolean resgateFidelidade = false;

    @Column(name = "comparecimento_em")
    private LocalDateTime comparecimentoEm;

    @Column(name = "comparecimento_por", length = 50)
    private String comparecimentoPor;

    @Column(name = "criado_em", nullable = false, updatable = false)
    private LocalDateTime criadoEm;

    @PrePersist
    public void prePersist() {
        this.criadoEm = LocalDateTime.now();

        if (this.status == null || this.status.isBlank()) {
            this.status = "PENDENTE";
        }
    }
}
