package com.barbearia.agendamentos.dto;

import com.barbearia.agendamentos.entity.Servico;

import java.math.BigDecimal;

public record ServicoPublicoResponseDTO(
        Long id,
        String nome,
        BigDecimal preco,
        Integer duracaoMinutos,
        Long barbeiroId
) {

    public static ServicoPublicoResponseDTO fromEntity(Servico servico) {
        return new ServicoPublicoResponseDTO(
                servico.getId(), servico.getNome(), servico.getPreco(), servico.getDuracaoMinutos(), servico.getBarbeiroId());
    }
}
