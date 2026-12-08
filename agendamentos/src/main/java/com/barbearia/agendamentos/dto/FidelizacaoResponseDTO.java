package com.barbearia.agendamentos.dto;

import com.barbearia.agendamentos.entity.Agendamento;
import java.time.LocalDate;
import java.time.ZoneId;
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
        LocalDate ultimoAgendamentoDecorrido,
        Integer frequenciaRetornoDias,
        LocalDate proximoLembrete,
        LocalDate ultimoAvisoAceito
) {
    private record Par(Long cliente, Long barbeiro) {}
    private static final Comparator<Agendamento> ORDEM = Comparator.comparing(Agendamento::getDataHora)
            .thenComparing(Agendamento::getId);

    public static List<FidelizacaoResponseDTO> deAgendamentos(List<Agendamento> reservasPermitidas) {
        return deAgendamentos(reservasPermitidas, LocalDate.now(ZoneId.of("America/Fortaleza")));
    }

    static List<FidelizacaoResponseDTO> deAgendamentos(List<Agendamento> reservasPermitidas, LocalDate hoje) {
        var ultimos = new HashMap<Par, Agendamento>();
        var decorridos = new HashMap<Par, Agendamento>();
        for (var a : reservasPermitidas) {
            if ("CANCELADO".equals(a.getStatus()) || a.getCliente() == null || a.getBarbeiro() == null
                    || a.getDataHora() == null || a.getId() == null) continue;
            Long cliente = a.getCliente().getId(), barbeiro = a.getBarbeiro().getId();
            if (cliente == null || barbeiro == null) continue;
            var par = new Par(cliente, barbeiro);
            ultimos.merge(par, a, (x,y) -> ORDEM.compare(x,y) >= 0 ? x : y);
            if ("AGENDADO".equals(a.getStatus()) && !a.getDataHora().toLocalDate().isAfter(hoje)) {
                decorridos.merge(par, a, (x,y) -> ORDEM.compare(x,y) >= 0 ? x : y);
            }
        }
        return ultimos.entrySet().stream()
                .filter(e -> "AGENDADO".equals(e.getValue().getStatus()))
                .map(e -> fromEntity(e.getValue(), decorridos.get(e.getKey())))
                .sorted(Comparator.comparing(FidelizacaoResponseDTO::proximoLembrete, Comparator.nullsLast(Comparator.naturalOrder()))
                        .thenComparing(FidelizacaoResponseDTO::ultimoAgendamentoDecorrido, Comparator.nullsLast(Comparator.naturalOrder()))
                        .thenComparing(FidelizacaoResponseDTO::id))
                .toList();
    }

    private static FidelizacaoResponseDTO fromEntity(Agendamento a, Agendamento decorrido) {
        var ultimo = a.getDataHora().toLocalDate();
        var ultimoDecorrido = decorrido == null ? null : decorrido.getDataHora().toLocalDate();
        Integer dias = a.getFrequenciaRetornoDias();
        if (dias != null && !List.of(15,20,30).contains(dias)) dias = null;
        var aviso = dias == null || a.getRetornoNotificadoEm() == null ? null : a.getRetornoNotificadoEm().toLocalDate();
        var proximo = dias == null ? null : Objects.requireNonNullElse(aviso, ultimo).plusDays(dias);
        return new FidelizacaoResponseDTO(a.getId(),
                new AgendamentoAdminResponseDTO.ClienteResumo(a.getCliente().getNome(), a.getCliente().getTelefone()),
                new AgendamentoAdminResponseDTO.BarbeiroResumo(a.getBarbeiro().getNome()),
                ultimo, ultimoDecorrido, dias, proximo, aviso);
    }
}
