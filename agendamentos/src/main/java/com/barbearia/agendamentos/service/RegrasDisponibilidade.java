package com.barbearia.agendamentos.service;

import com.barbearia.agendamentos.entity.Agendamento;
import com.barbearia.agendamentos.entity.Bloqueio;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.List;
import java.util.Set;

/** Regras puras de grade, cobertura e sobreposição; independentes de persistência. */
final class RegrasDisponibilidade {
    private RegrasDisponibilidade() {}
    private static final LocalTime INICIO_EXPEDIENTE = LocalTime.of(8, 0);
    private static final LocalTime FIM_EXPEDIENTE = LocalTime.of(19, 0);
    private static final int GRADE_RESERVA_MINUTOS = 45;
    private static final int INTERVALO_LIBERACAO_MINUTOS = 30;

    static boolean possuiLiberacaoCompleta(
            LocalTime inicio,
            int duracaoMinutos,
            Set<LocalTime> horariosLiberados
    ) {

        LocalTime fim = inicio.plusMinutes(duracaoMinutos);
        if (!fim.isAfter(inicio)) return false;

        // Cada liberação existente representa 30 minutos, mesmo quando
        // a grade pública passa a ter 45 minutos.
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

    /** Cada turno tem a própria âncora; liberações de dia inteiro abrem 08–19h.
     * Liberações parciais excepcionais mantêm seus intervalos históricos de 30 min.
     */
    static List<LocalTime> gerarSlots(LocalDate data, int duracaoMinutos,
            boolean diaInteiroLiberado, Set<LocalTime> horariosLiberados) {
        var slots = new java.util.TreeSet<LocalTime>();
        if (diaInteiroLiberado) {
            adicionarGrade(slots, INICIO_EXPEDIENTE, FIM_EXPEDIENTE, duracaoMinutos);
        } else {
            switch (data.getDayOfWeek()) {
                case MONDAY, WEDNESDAY, THURSDAY, FRIDAY -> {
                    adicionarGrade(slots, LocalTime.of(9, 0), LocalTime.NOON, duracaoMinutos);
                    adicionarGrade(slots, LocalTime.of(14, 0), FIM_EXPEDIENTE, duracaoMinutos);
                }
                case TUESDAY -> adicionarGrade(slots, LocalTime.of(14, 0), FIM_EXPEDIENTE, duracaoMinutos);
                case SATURDAY -> adicionarGrade(slots, LocalTime.of(9, 0), LocalTime.of(18, 0), duracaoMinutos);
                case SUNDAY -> { }
            }
            // Unir liberações adjacentes antes de gerar a grade da exceção.
            LocalTime inicio = null, fim = null;
            for (LocalTime horario : horariosLiberados.stream().sorted().toList()) {
                LocalTime limite = horario.plusMinutes(INTERVALO_LIBERACAO_MINUTOS);
                if (inicio == null || horario.isAfter(fim)) {
                    if (inicio != null) adicionarExcecao(slots, data, inicio, fim, duracaoMinutos);
                    inicio = horario;
                    fim = limite;
                } else if (limite.isAfter(fim)) {
                    fim = limite;
                }
            }
            if (inicio != null) adicionarExcecao(slots, data, inicio, fim, duracaoMinutos);
        }
        return List.copyOf(slots);
    }

    private static void adicionarExcecao(Set<LocalTime> slots, LocalDate data,
            LocalTime inicio, LocalTime fim, int duracao) {
        var candidatos = new java.util.TreeSet<LocalTime>();
        adicionarGrade(candidatos, inicio, fim, duracao);
        candidatos.stream().filter(h -> !ExpedienteSemanal.contem(data, h, duracao)).forEach(slots::add);
    }

    private static void adicionarGrade(Set<LocalTime> slots, LocalTime abertura,
            LocalTime fechamento, int duracao) {
        if (duracao <= 0 || duracao > 660) return;
        for (LocalTime atual = abertura; atual.isBefore(fechamento);
                atual = atual.plusMinutes(GRADE_RESERVA_MINUTOS)) {
            LocalTime fim = atual.plusMinutes(duracao);
            if (fim.isAfter(atual) && !fim.isAfter(fechamento)
                    && !atual.isBefore(INICIO_EXPEDIENTE) && !fim.isAfter(FIM_EXPEDIENTE)) {
                slots.add(atual);
            }
        }
    }
}
