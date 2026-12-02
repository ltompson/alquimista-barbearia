package com.barbearia.agendamentos.dto;

import com.barbearia.agendamentos.entity.DiaDisponivel;

import java.time.LocalDate;
import java.time.LocalTime;

public record DiaDisponivelAdminResponseDTO(
        Long id,
        LocalDate data,
        LocalTime horario,
        Long barbeiroId,
        String motivo
) {

    public static DiaDisponivelAdminResponseDTO fromEntity(DiaDisponivel dia) {
        return new DiaDisponivelAdminResponseDTO(
                dia.getId(), dia.getData(), dia.getHorario(), dia.getBarbeiroId(), dia.getMotivo());
    }
}
