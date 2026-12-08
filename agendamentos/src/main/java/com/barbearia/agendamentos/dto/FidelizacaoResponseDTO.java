package com.barbearia.agendamentos.dto;

import com.barbearia.agendamentos.entity.Agendamento;
import java.time.LocalDate;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Objects;

/** Resposta exclusiva da consulta autenticada de fidelização; IDs internos não são expostos. */
public record FidelizacaoResponseDTO(
        Long id,
        AgendamentoAdminResponseDTO.ClienteResumo cliente,
        AgendamentoAdminResponseDTO.BarbeiroResumo barbeiro,
        LocalDate ultimoAgendamento,
        Integer frequenciaRetornoDias,
        LocalDate proximoLembrete,
        LocalDate ultimoAvisoAceito
) {
    private record Par(Long cliente, Long barbeiro) {}
    private static final Comparator<Agendamento> ORDEM = Comparator.comparing(Agendamento::getDataHora)
            .thenComparing(Agendamento::getId);

    public static List<FidelizacaoResponseDTO> deAgendamentos(List<Agendamento> reservasPermitidas) {
        var ultimos = new HashMap<Par, Agendamento>();
        for (var a : reservasPermitidas) {
            if ("CANCELADO".equals(a.getStatus()) || a.getCliente() == null || a.getBarbeiro() == null
                    || a.getDataHora() == null || a.getId() == null) continue;
            Long cliente = a.getCliente().getId(), barbeiro = a.getBarbeiro().getId();
            if (cliente == null || barbeiro == null) continue;
            ultimos.merge(new Par(cliente, barbeiro), a, (x,y) -> ORDEM.compare(x,y) >= 0 ? x : y);
        }
        return ultimos.values().stream()
                .filter(a -> "AGENDADO".equals(a.getStatus()))
                .filter(a -> a.getFrequenciaRetornoDias() != null && List.of(15,20,30).contains(a.getFrequenciaRetornoDias()))
                .map(FidelizacaoResponseDTO::fromEntity)
                .sorted(Comparator.comparing(FidelizacaoResponseDTO::proximoLembrete).thenComparing(FidelizacaoResponseDTO::id))
                .toList();
    }

    private static FidelizacaoResponseDTO fromEntity(Agendamento a) {
        var ultimo = a.getDataHora().toLocalDate();
        var aviso = a.getRetornoNotificadoEm() == null ? null : a.getRetornoNotificadoEm().toLocalDate();
        int dias = a.getFrequenciaRetornoDias();
        return new FidelizacaoResponseDTO(a.getId(),
                new AgendamentoAdminResponseDTO.ClienteResumo(a.getCliente().getNome(), a.getCliente().getTelefone()),
                new AgendamentoAdminResponseDTO.BarbeiroResumo(a.getBarbeiro().getNome()),
                ultimo, dias, Objects.requireNonNullElse(aviso, ultimo).plusDays(dias), aviso);
    }
}
