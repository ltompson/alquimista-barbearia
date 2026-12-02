package com.barbearia.agendamentos.entity;

import jakarta.persistence.*;
import java.time.LocalDate;
import java.time.LocalTime;

@Entity
@Table(name = "bloqueios")
public class Bloqueio {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    private LocalDate data;

    private LocalTime horario;

    @Column(name = "fim_horario")
    private LocalTime fimHorario;

    @Enumerated(EnumType.STRING)
    @Column(name = "modalidade", nullable = false)
    private ModalidadeBloqueio modalidade;

    @Column(name = "turno")
    private String turno;

    @Column(name = "barbeiro_id")
    private Long barbeiroId;

    private String motivo;

    // getters e setters

    public Long getId() {
        return id;
    }

    public LocalDate getData() {
        return data;
    }

    public void setData(LocalDate data) {
        this.data = data;
    }

    public LocalTime getHorario() {
        return horario;
    }

    public void setHorario(LocalTime horario) {
        this.horario = horario;
    }

    public LocalTime getFimHorario() { return fimHorario; }
    public void setFimHorario(LocalTime fimHorario) { this.fimHorario = fimHorario; }
    public ModalidadeBloqueio getModalidade() { return modalidade; }
    public void setModalidade(ModalidadeBloqueio modalidade) { this.modalidade = modalidade; }
    public String getTurno() { return turno; }
    public void setTurno(String turno) { this.turno = turno; }

    public Long getBarbeiroId() {
        return barbeiroId;
    }

    public void setBarbeiroId(Long barbeiroId) {
        this.barbeiroId = barbeiroId;
    }

    public String getMotivo() {
        return motivo;
    }

    public void setMotivo(String motivo) {
        this.motivo = motivo;
    }
}
