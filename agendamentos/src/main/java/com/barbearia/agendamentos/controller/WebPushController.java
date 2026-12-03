package com.barbearia.agendamentos.controller;

import com.barbearia.agendamentos.service.WebPushService;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;
import java.util.List;

@RestController
@RequestMapping("/api/notificacoes")
public class WebPushController {
    private final WebPushService service;
    public WebPushController(WebPushService service) { this.service = service; }
    public record Inscricao(String endpoint,String nome,boolean novos,boolean cancelamentos,boolean reagendamentos, String p256dh, String auth, Boolean exibirCliente) {}
    public record Endpoint(String endpoint) {}
    @GetMapping("/config")
    public WebPushService.Config config() { return service.config(); }
    @GetMapping("/dispositivos")
    public List<WebPushService.Dispositivo> listar(Authentication a) { return service.listar(a.getName()); }
    @PostMapping("/dispositivos") @ResponseStatus(HttpStatus.NO_CONTENT)
    public void cadastrar(Authentication a, @RequestBody Inscricao r) {
        service.cadastrar(a.getName(),r.endpoint(),r.nome(),r.novos(),r.cancelamentos(),r.reagendamentos(),r.p256dh(),r.auth(),Boolean.TRUE.equals(r.exibirCliente()));
    }
    @DeleteMapping("/dispositivos/{id}") @ResponseStatus(HttpStatus.NO_CONTENT)
    public void remover(Authentication a,@PathVariable long id) { service.remover(a.getName(),id); }
    @PostMapping("/desativar") @ResponseStatus(HttpStatus.NO_CONTENT)
    public void desativar(Authentication a,@RequestBody Endpoint r) { service.removerAtual(a.getName(),r.endpoint()); }
    @PostMapping("/dispositivos/{id}/teste") @ResponseStatus(HttpStatus.ACCEPTED)
    public void teste(Authentication a,@PathVariable long id) { service.testar(a.getName(),id); }
}
