package com.barbearia.agendamentos.dto;

import com.barbearia.agendamentos.entity.DiaDisponivel;

import java.time.LocalDate;
import java.time.LocalTime;

public record DiaDisponivelPublicoResponseDTO(LocalDate data, LocalTime horario) {

    public static DiaDisponivelPublicoResponseDTO fromEntity(DiaDisponivel dia) {
        return new DiaDisponivelPublicoResponseDTO(dia.getData(), dia.getHorario());
    }
}
