package com.barbearia.agendamentos.exception;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.dao.DataAccessResourceFailureException;
import org.springframework.dao.TransientDataAccessResourceException;
import org.springframework.dao.QueryTimeoutException;
import org.springframework.transaction.CannotCreateTransactionException;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.web.bind.MissingServletRequestParameterException;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;
import org.springframework.web.servlet.resource.NoResourceFoundException;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

import java.time.LocalDateTime;
import java.util.HashMap;
import java.util.Map;

@RestControllerAdvice
public class GlobalExceptionHandler {

    private static final Logger log =
            LoggerFactory.getLogger(GlobalExceptionHandler.class);

    @ExceptionHandler(AccessDeniedException.class)
    public ResponseEntity<Map<String, Object>> handleAccessDenied(
            AccessDeniedException ex
    ) {
        return criarResposta(
                HttpStatus.FORBIDDEN,
                "Você não tem permissão para realizar esta operação."
        );
    }

    @ExceptionHandler(RecursoNaoEncontradoException.class)
    public ResponseEntity<Map<String, Object>> handleRecursoNaoEncontrado(
            RecursoNaoEncontradoException ex
    ) {
        return criarResposta(
                HttpStatus.NOT_FOUND,
                ex.getMessage()
        );
    }

    @ExceptionHandler(ConflitoNegocioException.class)
    public ResponseEntity<Map<String, Object>> handleConflitoNegocio(
            ConflitoNegocioException ex
    ) {
        return criarResposta(
                HttpStatus.CONFLICT,
                ex.getMessage()
        );
    }

    @ExceptionHandler(IllegalArgumentException.class)
    public ResponseEntity<Map<String, Object>> handleArgumentoInvalido(
            IllegalArgumentException ex
    ) {
        return criarResposta(
                HttpStatus.BAD_REQUEST,
                ex.getMessage()
        );
    }

    @ExceptionHandler({DataAccessResourceFailureException.class,
            TransientDataAccessResourceException.class, QueryTimeoutException.class,
            CannotCreateTransactionException.class})
    public ResponseEntity<Map<String, Object>> handleBancoIndisponivel(Exception ex) {
        log.warn("Banco temporariamente indisponível: {}", ex.getClass().getSimpleName());
        return criarResposta(HttpStatus.SERVICE_UNAVAILABLE,
                "Agenda temporariamente indisponível. Aguarde alguns instantes e consulte novamente.");
    }

    @ExceptionHandler({HttpMessageNotReadableException.class,
            MissingServletRequestParameterException.class, MethodArgumentTypeMismatchException.class})
    public ResponseEntity<Map<String, Object>> handleRequisicaoInvalida(Exception ex) {
        return criarResposta(HttpStatus.BAD_REQUEST, "Dados da requisição inválidos.");
    }

    @ExceptionHandler(NoResourceFoundException.class)
    public ResponseEntity<Map<String, Object>> handleRotaNaoEncontrada(NoResourceFoundException ex) {
        return criarResposta(HttpStatus.NOT_FOUND, "Recurso não encontrado.");
    }

    @ExceptionHandler(org.springframework.web.server.ResponseStatusException.class)
    public ResponseEntity<Map<String, Object>> handleStatus(org.springframework.web.server.ResponseStatusException ex) {
        return criarResposta(HttpStatus.valueOf(ex.getStatusCode().value()), "Não foi possível concluir a operação.");
    }

    @ExceptionHandler(Exception.class)
    public ResponseEntity<Map<String, Object>> handleErroInterno(
            Exception ex
    ) {
        log.error("Erro não tratado durante o processamento: {}", ex.getClass().getSimpleName());

        return criarResposta(
                HttpStatus.INTERNAL_SERVER_ERROR,
                "Ocorreu um erro interno. Tente novamente mais tarde."
        );
    }

    private ResponseEntity<Map<String, Object>> criarResposta(
            HttpStatus status,
            String mensagem
    ) {
        Map<String, Object> erro = new HashMap<>();

        erro.put("timestamp", LocalDateTime.now());
        erro.put("status", status.value());
        erro.put("erro", mensagem);

        return ResponseEntity.status(status).body(erro);
    }
}