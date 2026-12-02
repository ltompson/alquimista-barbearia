package com.barbearia.agendamentos.dto;

import com.barbearia.agendamentos.entity.Barbeiro;

public record BarbeiroAdminResponseDTO(
        Long id,
        String nome,
        String telefone,
        Boolean ativo
) {

    public static BarbeiroAdminResponseDTO fromEntity(Barbeiro barbeiro) {
        return new BarbeiroAdminResponseDTO(
                barbeiro.getId(), barbeiro.getNome(), barbeiro.getTelefone(), barbeiro.getAtivo());
    }
}
