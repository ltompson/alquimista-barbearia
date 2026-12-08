package com.barbearia.agendamentos.controller;

import com.barbearia.agendamentos.service.WebPushService;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RestController;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;

@RestController
public class RetornoJobController {
    private final WebPushService webPush;
    private final String token;

    public RetornoJobController(WebPushService webPush,
                                @Value("${app.retorno.job-token:}") String token) {
        this.webPush = webPush;
        this.token = token == null ? "" : token;
    }

    @PostMapping("/api/jobs/retornos")
    public ResponseEntity<Void> processar(
            @RequestHeader(name = "X-Return-Job-Token", required = false) String recebido) {
        // A rota fica inativa até receber um segredo independente de 256 bits.
        if (!token.matches("[a-fA-F0-9]{64}")) return ResponseEntity.notFound().build();
        if (recebido == null || !recebido.matches("[a-fA-F0-9]{64}")
                || !MessageDigest.isEqual(token.getBytes(StandardCharsets.US_ASCII),
                recebido.getBytes(StandardCharsets.US_ASCII))) {
            return ResponseEntity.status(HttpStatus.FORBIDDEN).build();
        }
        // Sem dados pessoais na resposta; o processamento usa as inscrições existentes.
        return webPush.processarRetornosAgendados()
                ? ResponseEntity.noContent().build()
                : ResponseEntity.status(HttpStatus.SERVICE_UNAVAILABLE).build();
    }
}
