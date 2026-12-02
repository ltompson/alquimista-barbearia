package com.barbearia.agendamentos.entity;

import jakarta.persistence.*;

@Entity
@Table(name = "bloqueio_agendamentos", uniqueConstraints =
        @UniqueConstraint(name = "uk_bloqueio_agendamento", columnNames = {"bloqueio_id", "agendamento_id"}))
public class BloqueioAgendamentoAfetado {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "bloqueio_id", nullable = false)
    private Bloqueio bloqueio;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "agendamento_id", nullable = false)
    private Agendamento agendamento;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 30)
    private BloqueioContatoStatus status = BloqueioContatoStatus.PENDENTE_CONTATO;

    public Long getId() { return id; }
    public Bloqueio getBloqueio() { return bloqueio; }
    public void setBloqueio(Bloqueio bloqueio) { this.bloqueio = bloqueio; }
    public Agendamento getAgendamento() { return agendamento; }
    public void setAgendamento(Agendamento agendamento) { this.agendamento = agendamento; }
    public BloqueioContatoStatus getStatus() { return status; }
    public void setStatus(BloqueioContatoStatus status) { this.status = status; }
}
