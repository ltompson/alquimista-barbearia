
package com.barbearia.agendamentos.exception;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.AccessDeniedException;

import java.time.LocalDateTime;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;

class GlobalExceptionHandlerTest {

    private GlobalExceptionHandler handler;

    @BeforeEach
    void setUp() {
        handler = new GlobalExceptionHandler();
    }

    @Test
    void deveRetornar400ParaArgumentoInvalido() {

        ResponseEntity<Map<String, Object>> resposta =
                handler.handleArgumentoInvalido(
                        new IllegalArgumentException("Data inválida.")
                );

        assertEquals(
                HttpStatus.BAD_REQUEST,
                resposta.getStatusCode()
        );

        assertEquals(
                400,
                resposta.getBody().get("status")
        );

        assertEquals(
                "Data inválida.",
                resposta.getBody().get("erro")
        );

        assertNotNull(resposta.getBody().get("timestamp"));
    }

    @Test
    void deveRetornar403ParaAcessoNegado() {

        ResponseEntity<Map<String, Object>> resposta =
                handler.handleAccessDenied(
                        new AccessDeniedException("Detalhe interno da autorização.")
                );

        assertEquals(
                HttpStatus.FORBIDDEN,
                resposta.getStatusCode()
        );

        assertEquals(
                403,
                resposta.getBody().get("status")
        );

        assertEquals(
                "Você não tem permissão para realizar esta operação.",
                resposta.getBody().get("erro")
        );

        assertNotNull(resposta.getBody().get("timestamp"));
    }

    @Test
    void deveRetornar404ParaRecursoNaoEncontrado() {

        ResponseEntity<Map<String, Object>> resposta =
                handler.handleRecursoNaoEncontrado(
                        new RecursoNaoEncontradoException(
                                "Agendamento não encontrado."
                        )
                );

        assertEquals(
                HttpStatus.NOT_FOUND,
                resposta.getStatusCode()
        );

        assertEquals(
                404,
                resposta.getBody().get("status")
        );

        assertEquals(
                "Agendamento não encontrado.",
                resposta.getBody().get("erro")
        );

        assertNotNull(resposta.getBody().get("timestamp"));
    }

    @Test
    void deveRetornar409ParaConflitoDeNegocio() {

        ResponseEntity<Map<String, Object>> resposta =
                handler.handleConflitoNegocio(
                        new ConflitoNegocioException(
                                "Este horário já está ocupado."
                        )
                );

        assertEquals(
                HttpStatus.CONFLICT,
                resposta.getStatusCode()
        );

        assertEquals(
                409,
                resposta.getBody().get("status")
        );

        assertEquals(
                "Este horário já está ocupado.",
                resposta.getBody().get("erro")
        );

        assertNotNull(resposta.getBody().get("timestamp"));
    }

    @Test
    void indisponibilidadeNaoExpoeDetalhesDoBanco() {
        var resposta = handler.handleBancoIndisponivel(
                new org.springframework.dao.DataAccessResourceFailureException("segredo fictício"));
        assertEquals(HttpStatus.SERVICE_UNAVAILABLE, resposta.getStatusCode());
        assertEquals(503, resposta.getBody().get("status"));
        assertFalse(resposta.getBody().get("erro").toString().contains("segredo fictício"));
    }

    @Test
    void deveRetornar500ComMensagemGenericaParaErroInterno() {

        String detalheInterno =
                "Falha de conexão com o banco. Senha: segredo123.";

        ResponseEntity<Map<String, Object>> resposta =
                handler.handleErroInterno(
                        new RuntimeException(detalheInterno)
                );

        assertEquals(
                HttpStatus.INTERNAL_SERVER_ERROR,
                resposta.getStatusCode()
        );

        assertEquals(
                500,
                resposta.getBody().get("status")
        );

        assertEquals(
                "Ocorreu um erro interno. Tente novamente mais tarde.",
                resposta.getBody().get("erro")
        );

        assertFalse(
                resposta.getBody().get("erro").toString()
                        .contains(detalheInterno)
        );

        assertNotNull(resposta.getBody().get("timestamp"));
    }
}
