package com.barbearia.agendamentos.dto;

import com.barbearia.agendamentos.entity.Barbeiro;

public record BarbeiroPublicoResponseDTO(Long id, String nome) {

    public static BarbeiroPublicoResponseDTO fromEntity(Barbeiro barbeiro) {
        return new BarbeiroPublicoResponseDTO(barbeiro.getId(), barbeiro.getNome());
    }
}
