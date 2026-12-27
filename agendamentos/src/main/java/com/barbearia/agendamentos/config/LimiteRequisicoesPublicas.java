package com.barbearia.agendamentos.config;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.time.Clock;

/**
 * Protecao de capacidade por instancia, sem armazenamento de IP ou dados pessoais.
 * Limites globais e independentes para as tres operacoes publicas de escrita.
 * Nao confia em cabecalhos de IP enviados pelo cliente.
 */
public final class LimiteRequisicoesPublicas extends OncePerRequestFilter {
    private final Clock clock;
    private final Janela reservas = new Janela(15);
    private final Janela login = new Janela(30);
    private final Janela recuperacao = new Janela(10);
    private final Janela retornos = new Janela(6);
    private final Janela cartoes = new Janela(60);

    public LimiteRequisicoesPublicas() {
        this(Clock.systemUTC());
    }

    LimiteRequisicoesPublicas(Clock clock) {
        this.clock = clock;
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response,
                                    FilterChain chain) throws ServletException, IOException {
        String path = request.getServletPath();
        if (path == null || path.isEmpty()) {
            path = request.getRequestURI().substring(request.getContextPath().length());
        }
        Janela janela = !"POST".equals(request.getMethod()) ? null : switch (path) {
            case "/api/agendamentos" -> reservas;
            case "/api/auth/login" -> login;
            case "/api/auth/recuperar-senha" -> recuperacao;
            case "/api/jobs/retornos" -> retornos;
            case "/api/fidelidade/cartao" -> cartoes;
            default -> null;
        };
        if (janela != null) {
            long espera = janela.consumir(clock.millis());
            if (espera > 0) {
                response.setStatus(429);
                response.setHeader("Retry-After", Long.toString(espera));
                response.setHeader("Cache-Control", "no-store");
                response.setContentType("application/json");
                response.setCharacterEncoding("UTF-8");
                response.getWriter().write("{\"erro\":\"Muitas solicitações. Aguarde alguns instantes e tente novamente.\"}");
                return;
            }
        }
        chain.doFilter(request, response);
    }

    // Janela deslizante real: memoria constante, independente de quantidade de origens.
    private static final class Janela {
        private final long[] instantes;
        private int inicio;
        private int quantidade;
        Janela(int limite) { instantes = new long[limite]; }

        synchronized long consumir(long agora) {
            while (quantidade > 0 && agora - instantes[inicio] >= 60_000) {
                inicio = (inicio + 1) % instantes.length;
                quantidade--;
            }
            if (quantidade == instantes.length) {
                return Math.max(1, (60_000 - (agora - instantes[inicio]) + 999) / 1000);
            }
            instantes[(inicio + quantidade) % instantes.length] = agora;
            quantidade++;
            return 0;
        }
    }
}
