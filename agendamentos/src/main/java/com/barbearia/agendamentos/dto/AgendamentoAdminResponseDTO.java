package com.barbearia.agendamentos.dto;

import com.barbearia.agendamentos.entity.Agendamento;

import java.time.LocalDateTime;

public record AgendamentoAdminResponseDTO(
        Long id,
        ClienteResumo cliente,
        BarbeiroResumo barbeiro,
        ServicoResumo servico,
        LocalDateTime dataHora,
        String status,
        String comparecimento,
        boolean resgateFidelidade,
        Integer duracaoMinutos,
        LocalDateTime comparecimentoEm
) {

    public AgendamentoAdminResponseDTO(Long id, ClienteResumo cliente, BarbeiroResumo barbeiro,
            ServicoResumo servico, LocalDateTime dataHora, String status) {
        this(id, cliente, barbeiro, servico, dataHora, status, "PENDENTE", false, null, null);
    }

    public static AgendamentoAdminResponseDTO fromEntity(Agendamento agendamento) {
        ClienteResumo cliente = agendamento.getCliente() == null ? null
                : new ClienteResumo(agendamento.getCliente().getNome(), agendamento.getCliente().getTelefone());
        BarbeiroResumo barbeiro = agendamento.getBarbeiro() == null ? null
                : new BarbeiroResumo(agendamento.getBarbeiro().getNome());
        ServicoResumo servico = agendamento.getServico() == null ? null
                : new ServicoResumo(agendamento.getServico().getNome());

        return new AgendamentoAdminResponseDTO(
                agendamento.getId(), cliente, barbeiro, servico,
                agendamento.getDataHora(), agendamento.getStatus(),
                agendamento.getComparecimento(), agendamento.isResgateFidelidade(), agendamento.getDuracaoMinutos(), agendamento.getComparecimentoEm());
    }

    public record ClienteResumo(String nome, String telefone) { }
    public record BarbeiroResumo(String nome) { }
    public record ServicoResumo(String nome) { }
}
