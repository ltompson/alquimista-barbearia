package com.barbearia.agendamentos.dto;

import com.barbearia.agendamentos.entity.Cliente;

public record ClienteAdminResponseDTO(String nome) {

    public static ClienteAdminResponseDTO fromEntity(Cliente cliente) {
        return new ClienteAdminResponseDTO(cliente.getNome());
    }
}
