package com.barbearia.agendamentos.service;

import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.LocalTime;

/**
 * Expediente padrão da barbearia. A agenda é aberta automaticamente
 * nos dias úteis e no sábado; liberações administrativas permitem exceções.
 */
final class ExpedienteSemanal {

    private ExpedienteSemanal() {}

    static boolean horarioEspecial(LocalTime horario) {
        return horario.equals(LocalTime.of(11, 15)) || horario.equals(LocalTime.of(18, 15));
    }

    static boolean inicioValido(LocalTime horario) {
        return horario.getSecond() == 0 && horario.getNano() == 0
                && (horario.getMinute() % 30 == 0 || horarioEspecial(horario));
    }

    static boolean inicioReservaValido(LocalTime horario) {
        return horario.getSecond() == 0 && horario.getNano() == 0 && horario.getMinute() % 5 == 0;
    }

    static boolean fimBloqueioValido(LocalTime horario) {
        return inicioValido(horario) || horario.equals(LocalTime.of(11, 45))
                || horario.equals(LocalTime.of(18, 45));
    }

    static boolean possuiExpediente(LocalDate data) {
        return data.getDayOfWeek() != DayOfWeek.SUNDAY;
    }

    static boolean contem(LocalDate data, LocalTime inicio, int duracaoMinutos) {
        if (duracaoMinutos <= 0 || duracaoMinutos > 660 || !inicioReservaValido(inicio)) return false;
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
