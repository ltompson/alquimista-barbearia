package com.barbearia.agendamentos.dto;

import com.barbearia.agendamentos.entity.Agendamento;

import java.time.LocalDateTime;

public record AgendamentoPublicoResponseDTO(LocalDateTime dataHora, String status, Integer duracaoMinutos) {

    public static AgendamentoPublicoResponseDTO fromEntity(Agendamento agendamento) {
        return new AgendamentoPublicoResponseDTO(agendamento.getDataHora(), agendamento.getStatus(), agendamento.getDuracaoMinutos());
    }
}
