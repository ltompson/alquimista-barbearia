package com.barbearia.agendamentos.controller;

import com.barbearia.agendamentos.service.WebPushService;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class RetornoJobControllerTest {
    private final WebPushService push = mock(WebPushService.class);
    private final String token = "a".repeat(64); // somente fixture

    @Test
    void semConfiguracaoOuComSegredoFracoNaoProcessa() {
        assertEquals(404, new RetornoJobController(push, "").processar(token).getStatusCode().value());
        assertEquals(404, new RetornoJobController(push, "curto").processar(token).getStatusCode().value());
        verifyNoInteractions(push);
    }

    @Test
    void rejeitaRequisicaoSemSegredoOuComSegredoIncorreto() {
        var controller = new RetornoJobController(push, token);
        assertEquals(403, controller.processar(null).getStatusCode().value());
        assertEquals(403, controller.processar("b".repeat(64)).getStatusCode().value());
        verifyNoInteractions(push);
    }

    @Test
    void segredoValidoAutorizaSomenteProcessamentoSemRetornarDados() {
        when(push.processarRetornosAgendados()).thenReturn(true, false);
        var controller = new RetornoJobController(push, token);
        var resposta = controller.processar(token);
        assertEquals(204, resposta.getStatusCode().value());
        assertNull(resposta.getBody());
        assertEquals(503, controller.processar(token).getStatusCode().value());
        verify(push, times(2)).processarRetornosAgendados();
    }
}
