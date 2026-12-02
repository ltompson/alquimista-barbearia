package com.barbearia.agendamentos.service;

import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.Set;

/**
 * Expediente padrão da barbearia. A agenda é aberta automaticamente
 * nos dias úteis e no sábado; liberações administrativas permitem exceções.
 */
final class ExpedienteSemanal {

    private ExpedienteSemanal() {}

    private static final Set<LocalTime> HORARIOS_PADRAO = Set.of(
            LocalTime.of(9, 0), LocalTime.of(9, 30), LocalTime.of(10, 0), LocalTime.of(10, 30),
            LocalTime.of(11, 0), LocalTime.of(11, 15), LocalTime.of(14, 0), LocalTime.of(14, 30),
            LocalTime.of(15, 0), LocalTime.of(15, 30), LocalTime.of(16, 0), LocalTime.of(16, 30),
            LocalTime.of(17, 0), LocalTime.of(17, 30), LocalTime.of(18, 0), LocalTime.of(18, 15));

    static boolean horarioEspecial(LocalTime horario) {
        return horario.equals(LocalTime.of(11, 15)) || horario.equals(LocalTime.of(18, 15));
    }

    static boolean inicioValido(LocalTime horario) {
        return horario.getSecond() == 0 && horario.getNano() == 0
                && (horario.getMinute() % 30 == 0 || horarioEspecial(horario));
    }

    static boolean fimBloqueioValido(LocalTime horario) {
        return inicioValido(horario) || horario.equals(LocalTime.of(11, 45))
                || horario.equals(LocalTime.of(18, 45));
    }

    static boolean possuiExpediente(LocalDate data) {
        return data.getDayOfWeek() != DayOfWeek.SUNDAY;
    }

    static boolean contem(LocalDate data, LocalTime inicio, int duracaoMinutos) {
        if (duracaoMinutos <= 0 || !HORARIOS_PADRAO.contains(inicio)) return false;
        LocalTime fim = inicio.plusMinutes(duracaoMinutos);
        if (!fim.isAfter(inicio)) return false;

        return switch (data.getDayOfWeek()) {
            case MONDAY, WEDNESDAY, THURSDAY, FRIDAY ->
                    dentro(inicio, fim, 9, 12) || dentro(inicio, fim, 14, 19);
            case TUESDAY -> dentro(inicio, fim, 14, 19);
            case SATURDAY -> dentro(inicio, fim, 9, 18);
            case SUNDAY -> false;
        };
    }

    private static boolean dentro(LocalTime inicio, LocalTime fim, int abertura, int fechamento) {
        return !inicio.isBefore(LocalTime.of(abertura, 0))
                && !fim.isAfter(LocalTime.of(fechamento, 0));
    }
}
