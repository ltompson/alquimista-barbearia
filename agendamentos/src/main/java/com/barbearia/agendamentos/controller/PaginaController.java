package com.barbearia.agendamentos.controller;

import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ResponseBody;

@Controller
public class PaginaController {

    // Rotas explícitas da SPA; nenhuma rota /api é redirecionada.
    @GetMapping({"/admin/login", "/admin/painel"})
    public String painel() {
        return "forward:/index.html";
    }

    // A sondagem do processo não consulta o banco nem acorda o Neon.
    @GetMapping(value = "/healthz", produces = "text/plain")
    @ResponseBody
    public String health() {
        return "ok";
    }
}
