package com.barbearia.agendamentos.dto;

import com.barbearia.agendamentos.entity.Servico;

import java.math.BigDecimal;

public record ServicoAdminResponseDTO(
        Long id,
        String nome,
        BigDecimal preco,
        Integer duracaoMinutos,
        Boolean ativo,
        Long barbeiroId
) {

    public static ServicoAdminResponseDTO fromEntity(Servico servico) {
        return new ServicoAdminResponseDTO(
                servico.getId(), servico.getNome(), servico.getPreco(),
                servico.getDuracaoMinutos(), servico.getAtivo(), servico.getBarbeiroId());
    }
}
