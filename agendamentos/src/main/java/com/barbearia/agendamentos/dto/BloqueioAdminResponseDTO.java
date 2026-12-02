package com.barbearia.agendamentos.dto;

import com.barbearia.agendamentos.entity.Bloqueio;

import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;

public record BloqueioAdminResponseDTO(
        Long id,
        LocalDate data,
        LocalTime horario,
        LocalTime fimHorario,
        String modalidade,
        String turno,
        Long barbeiroId,
        String motivo,
        List<AgendamentoAfetadoDTO> agendamentosAfetados
) {

    public static BloqueioAdminResponseDTO fromEntity(Bloqueio bloqueio) {
        return new BloqueioAdminResponseDTO(
                bloqueio.getId(), bloqueio.getData(), bloqueio.getHorario(), bloqueio.getFimHorario(),
                bloqueio.getModalidade() == null ? modalidadeLegada(bloqueio) : bloqueio.getModalidade().name(),
                bloqueio.getTurno(), bloqueio.getBarbeiroId(), bloqueio.getMotivo(), List.of());
    }

    private static String modalidadeLegada(Bloqueio bloqueio) {
        return bloqueio.getHorario() == null ? "DIA_INTEIRO" : "HORARIO";
    }
}
