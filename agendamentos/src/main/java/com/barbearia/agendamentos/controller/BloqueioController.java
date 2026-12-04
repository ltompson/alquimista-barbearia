package com.barbearia.agendamentos.controller;

import com.barbearia.agendamentos.service.BloqueioService;
import com.barbearia.agendamentos.dto.BloqueioAdminResponseDTO;
import com.barbearia.agendamentos.dto.BloqueioRequestDTO;
import com.barbearia.agendamentos.dto.BloqueioContatoUpdateDTO;
import com.barbearia.agendamentos.dto.AgendamentoAfetadoDTO;
import org.springframework.security.core.Authentication;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.web.bind.annotation.*;
import java.time.LocalDate;
import java.util.List;

@RestController
@RequestMapping("/api/bloqueios")
@CrossOrigin
public class BloqueioController {

    private final BloqueioService service;

    public BloqueioController(BloqueioService service) {
        this.service = service;
    }

    // JwtFilter verifica o vínculo atual da conta antes de autenticar.
    // null representa apenas um ADMIN autenticado; nunca um funcionário sem vínculo.
    private Long escopo(Authentication authentication) {
        if (authentication == null || !authentication.isAuthenticated())
            throw new AccessDeniedException("Acesso restrito.");
        boolean admin = authentication.getAuthorities().stream().anyMatch(a -> "ROLE_ADMIN".equals(a.getAuthority()));
        boolean funcionario = authentication.getAuthorities().stream().anyMatch(a -> "ROLE_FUNCIONARIO".equals(a.getAuthority()));
        if ((admin || funcionario) && authentication.getDetails() instanceof Long id && id > 0)
            return id;
        if (admin && authentication.getDetails() == null) return null;
        throw new AccessDeniedException("Conta sem barbeiro vinculado.");
    }

    private void exigirBarbeiro(BloqueioRequestDTO request, Authentication authentication) {
        Long escopo = escopo(authentication);
        if (escopo != null && (request == null || !escopo.equals(request.barbeiroId())))
            throw new AccessDeniedException("Você só pode gerenciar a sua agenda.");
    }

    @PostMapping
    public BloqueioAdminResponseDTO criar(@RequestBody BloqueioRequestDTO bloqueio, Authentication authentication) {
        exigirBarbeiro(bloqueio, authentication);
        return service.criar(bloqueio);
    }

    @PostMapping("/previa")
    public List<AgendamentoAfetadoDTO> previa(@RequestBody BloqueioRequestDTO bloqueio, Authentication authentication) {
        exigirBarbeiro(bloqueio, authentication);
        return service.visualizarAfetados(bloqueio);
    }

    @GetMapping("/{id}/afetados")
    public List<AgendamentoAfetadoDTO> afetados(@PathVariable Long id, Authentication authentication) {
        return service.listarAfetados(id, escopo(authentication));
    }

    @PatchMapping("/{id}/agendamentos/{agendamentoId}/contato")
    public void atualizarContato(@PathVariable Long id, @PathVariable Long agendamentoId,
                                 @RequestBody BloqueioContatoUpdateDTO request, Authentication authentication) {
        service.atualizarContato(id, agendamentoId, request.status(), escopo(authentication));
    }

    @GetMapping
    public List<BloqueioAdminResponseDTO> listar(@RequestParam String data, Authentication authentication) {
        return service.listarPorData(LocalDate.parse(data), escopo(authentication));
    }

    @GetMapping("/todos")
    public List<BloqueioAdminResponseDTO> listarTodos(Authentication authentication) {
        return service.listarTodos(escopo(authentication));
    }

    @DeleteMapping("/{id}")
    public void deletar(@PathVariable Long id, Authentication authentication) {
        service.deletar(id, escopo(authentication));
    }
}
