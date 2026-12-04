package com.barbearia.agendamentos.service;

import com.barbearia.agendamentos.entity.Agendamento;
import com.barbearia.agendamentos.entity.Bloqueio;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;

/** Regras puras de grade, cobertura e sobreposição; independentes de persistência. */
final class RegrasDisponibilidade {
    private RegrasDisponibilidade() {}
    private static final LocalTime INICIO_EXPEDIENTE = LocalTime.of(8, 0);
    private static final LocalTime FIM_EXPEDIENTE = LocalTime.of(19, 0);
    private static final int GRADE_RESERVA_MINUTOS = 5;
    private static final int INTERVALO_LIBERACAO_MINUTOS = 30;

    static boolean possuiLiberacaoCompleta(
            LocalTime inicio,
            int duracaoMinutos,
            Set<LocalTime> horariosLiberados
    ) {

        LocalTime fim = inicio.plusMinutes(duracaoMinutos);
        if (!fim.isAfter(inicio)) return false;

        // Cada liberação existente representa 30 minutos, mesmo quando
        // o início da nova reserva está na grade de 5 minutos.
        LocalTime cursor = inicio;
        while (cursor.isBefore(fim)) {
            LocalTime cobertura = cursor;
            for (LocalTime liberado : horariosLiberados) {
                LocalTime fimLiberado = liberado.plusMinutes(INTERVALO_LIBERACAO_MINUTOS);
                if (!liberado.isAfter(cursor) && fimLiberado.isAfter(cobertura)) {
                    cobertura = fimLiberado;
                }
            }
            if (!cobertura.isAfter(cursor)) return false;
            cursor = cobertura;
        }
        return true;
    }

    static boolean possuiConflitoAgendamento(
            LocalDateTime inicio,
            LocalDateTime fim,
            List<Agendamento> agendamentos
    ) {

        return agendamentos.stream().anyMatch(agendamento -> {

            LocalDateTime inicioExistente = agendamento.getDataHora();

            if (inicioExistente == null) {
                return true;
            }

            // A duração histórica da reserva prevalece sobre a duração
            // atual do serviço vinculado.
            Integer duracao = agendamento.getDuracaoMinutos();

            // Falha fechada: uma reserva sem snapshot válido é tratada
            // conservadoramente como conflito.
            if (duracao == null || duracao <= 0) {
                return true;
            }

            LocalDateTime fimExistente =
                    inicioExistente.plusMinutes(duracao);

            return inicioExistente.isBefore(fim)
                    && fimExistente.isAfter(inicio);
        });
    }

    static boolean possuiConflitoBloqueio(
            LocalDateTime inicio,
            LocalDateTime fim,
            List<Bloqueio> bloqueios
    ) {

        return bloqueios.stream().anyMatch(bloqueio -> {

            if (bloqueio.getHorario() == null) {
                return true;
            }

            LocalDateTime inicioBloqueio =
                    bloqueio.getData().atTime(bloqueio.getHorario());

            LocalTime fimLocal = bloqueio.getFimHorario() == null
                    ? bloqueio.getHorario().plusMinutes(INTERVALO_LIBERACAO_MINUTOS)
                    : bloqueio.getFimHorario();

            LocalDateTime fimBloqueio =
                    bloqueio.getData().atTime(fimLocal);

            return inicioBloqueio.isBefore(fim)
                    && fimBloqueio.isAfter(inicio);
        });
    }

    static List<LocalTime> gerarSlots(int duracaoMinutos) {
        List<LocalTime> slots = new ArrayList<>();
        LocalTime atual = INICIO_EXPEDIENTE;
        while (atual.isBefore(FIM_EXPEDIENTE)
                && !atual.plusMinutes(duracaoMinutos).isAfter(FIM_EXPEDIENTE)
                && atual.plusMinutes(duracaoMinutos).isAfter(atual)) {
            slots.add(atual);
            atual = atual.plusMinutes(GRADE_RESERVA_MINUTOS);
        }
        return slots;
    }

}
