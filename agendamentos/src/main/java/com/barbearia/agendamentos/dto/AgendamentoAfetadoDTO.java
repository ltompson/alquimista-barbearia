package com.barbearia.agendamentos.dto;

import com.barbearia.agendamentos.entity.Agendamento;
import com.barbearia.agendamentos.entity.BloqueioAgendamentoAfetado;
import com.barbearia.agendamentos.entity.BloqueioContatoStatus;
import java.time.LocalDateTime;

public record AgendamentoAfetadoDTO(
        Long agendamentoId,
        String nomeCliente,
        String telefoneCliente,
        LocalDateTime dataHoraOriginal,
        String servico,
        BloqueioContatoStatus statusContato
) {
    public static AgendamentoAfetadoDTO daReserva(Agendamento agendamento) {
        return new AgendamentoAfetadoDTO(agendamento.getId(), agendamento.getCliente().getNome(),
                agendamento.getCliente().getTelefone(), agendamento.getDataHora(),
                agendamento.getServico().getNome(), BloqueioContatoStatus.PENDENTE_CONTATO);
    }

    public static AgendamentoAfetadoDTO doVinculo(BloqueioAgendamentoAfetado vinculo) {
        Agendamento agendamento = vinculo.getAgendamento();
        return new AgendamentoAfetadoDTO(agendamento.getId(), agendamento.getCliente().getNome(),
                agendamento.getCliente().getTelefone(), agendamento.getDataHora(),
                agendamento.getServico().getNome(), vinculo.getStatus());
    }
}
