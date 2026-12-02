
package com.barbearia.agendamentos.entity;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.Setter;

import java.time.LocalDate;
import java.time.LocalTime;

@Getter
@Setter
@Entity
@Table(name = "dias_disponiveis")
public class DiaDisponivel {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false)
    private LocalDate data;

    // NULL significa que o dia inteiro está disponível.
    // Preenchido significa que somente aquele horário foi liberado.
    @Column
    private LocalTime horario;

    @Column(name = "barbeiro_id", nullable = false)
    private Long barbeiroId;

    @Column(length = 255)
    private String motivo;
}
