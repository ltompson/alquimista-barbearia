package com.barbearia.agendamentos.dto;

import com.barbearia.agendamentos.entity.ModalidadeBloqueio;
import java.time.LocalDate;
import java.time.LocalTime;

public record BloqueioRequestDTO(
        LocalDate data,
        Long barbeiroId,
        ModalidadeBloqueio modalidade,
        LocalTime inicio,
        LocalTime fim,
        String turno,
        String motivo
) { }
