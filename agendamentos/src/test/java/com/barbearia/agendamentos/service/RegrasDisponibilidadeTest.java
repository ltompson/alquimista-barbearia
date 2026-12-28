package com.barbearia.agendamentos.service;

import com.barbearia.agendamentos.entity.Agendamento;
import com.barbearia.agendamentos.entity.Bloqueio;
import org.junit.jupiter.api.Test;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.List;
import java.util.Set;
import static org.junit.jupiter.api.Assertions.*;

class RegrasDisponibilidadeTest {
    private static final LocalDate DIA = LocalDate.of(2030, 1, 7);

    @Test
    void gradeDeQuarentaECincoReiniciaPorTurnoERespeitaDuracao() {
        var slots = RegrasDisponibilidade.gerarSlots(DIA, 45, false, Set.of());
        assertEquals(List.of(LocalTime.of(9,0), LocalTime.of(9,45), LocalTime.of(10,30),
                LocalTime.of(11,15), LocalTime.of(14,0), LocalTime.of(14,45),
                LocalTime.of(15,30), LocalTime.of(16,15), LocalTime.of(17,0), LocalTime.of(17,45)), slots);
        assertFalse(RegrasDisponibilidade.gerarSlots(DIA, 60, false, Set.of()).contains(LocalTime.of(11,15)));
        assertTrue(RegrasDisponibilidade.gerarSlots(DIA, 15, false, Set.of()).contains(LocalTime.of(18,30)));
        assertEquals(LocalTime.of(8,45), RegrasDisponibilidade.gerarSlots(DIA, 45, true, Set.of()).get(1));
        assertEquals(List.of(LocalTime.of(10,0)), RegrasDisponibilidade.gerarSlots(
                DIA.plusDays(6), 30, false, Set.of(LocalTime.of(10,0))));
    }

    @Test
    void liberacaoPrecisaCobrirDuracaoSemLacunas() {
        assertTrue(RegrasDisponibilidade.possuiLiberacaoCompleta(LocalTime.of(9,5), 45,
                Set.of(LocalTime.of(9,0),LocalTime.of(9,30))));
        assertFalse(RegrasDisponibilidade.possuiLiberacaoCompleta(LocalTime.of(9,5),45,
                Set.of(LocalTime.of(9,0),LocalTime.of(10,0))));
    }

    @Test
    void conflitoUsaDuracaoHistoricaEPermiteHorarioAdjacente() {
        Agendamento anterior = new Agendamento();
        anterior.setDataHora(DIA.atTime(9,0));
        anterior.setDuracaoMinutos(45);
        assertTrue(RegrasDisponibilidade.possuiConflitoAgendamento(DIA.atTime(9,40),DIA.atTime(10,0),List.of(anterior)));
        assertFalse(RegrasDisponibilidade.possuiConflitoAgendamento(DIA.atTime(9,45),DIA.atTime(10,15),List.of(anterior)));
        anterior.setDuracaoMinutos(null);
        assertTrue(RegrasDisponibilidade.possuiConflitoAgendamento(DIA.atTime(10,0),DIA.atTime(10,30),List.of(anterior)));
    }

    @Test
    void bloqueioDeDiaInteiroImpedeReserva() {
        Bloqueio bloqueio = new Bloqueio();
        bloqueio.setData(DIA);
        assertTrue(RegrasDisponibilidade.possuiConflitoBloqueio(DIA.atTime(9,0),DIA.atTime(9,30),List.of(bloqueio)));
    }
}
