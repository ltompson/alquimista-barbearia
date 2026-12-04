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
    void gradeDeCincoMinutosRespeitaFimDoDia() {
        List<LocalTime> slots = RegrasDisponibilidade.gerarSlots(45);
        assertEquals(LocalTime.of(8, 0), slots.get(0));
        assertEquals(LocalTime.of(8, 5), slots.get(1));
        assertEquals(LocalTime.of(18, 15), slots.get(slots.size()-1));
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
