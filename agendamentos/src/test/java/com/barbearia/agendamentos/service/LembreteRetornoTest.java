package com.barbearia.agendamentos.service;

import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class LembreteRetornoTest {
    @Test
    void aceitaSomenteFrequenciasPermitidasEOpcional() {
        for (Integer dias : new Integer[]{null, 15, 20, 30})
            assertDoesNotThrow(() -> AgendamentoService.validarFrequenciaRetorno(dias));
        for (int dias : new int[]{-1, 0, 1, 14, 16, 21, 31, 365})
            assertThrows(IllegalArgumentException.class,
                    () -> AgendamentoService.validarFrequenciaRetorno(dias));
    }
    @Test
    void mensagemMarcoRespeitaPrivacidadeEQuantidadeDeDias() {
        for (int dias : new int[]{15,20,25,30}) {
            assertTrue(WebPushService.mensagemMarco("Cliente\nQA", dias, true).contains("Cliente QA · Completou " + dias + " dias"));
            assertFalse(WebPushService.mensagemMarco("Cliente QA", dias, false).contains("Cliente QA"));
        }
    }
    @Test
    void mensagemRespeitaPreferenciaDePrivacidade() {
        String nome = "Cliente\nFictício";
        String privada = WebPushService.mensagemRetorno(nome, 20, false);
        assertFalse(privada.contains("Cliente"));
        assertTrue(privada.contains("20 dias"));
        String detalhada = WebPushService.mensagemRetorno(nome, 15, true);
        assertTrue(detalhada.contains("Cliente Fictício"));
        assertTrue(detalhada.contains("15 dias"));
    }
}
