package com.barbearia.agendamentos.controller;

import com.barbearia.agendamentos.entity.Servico;
import com.barbearia.agendamentos.dto.ServicoAdminResponseDTO;
import com.barbearia.agendamentos.service.ServicoService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.*;
import org.springframework.security.core.Authentication;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.web.bind.annotation.*;
import java.util.List;

@RestController
@RequestMapping("/api/servicos/meus")
@RequiredArgsConstructor
public class ServicoProprioController {
    private final ServicoService service;

    private Long escopo(Authentication auth) {
        if (auth == null || !auth.isAuthenticated()
                || auth.getAuthorities().stream().noneMatch(a -> "ROLE_FUNCIONARIO".equals(a.getAuthority()) || "ROLE_ADMIN".equals(a.getAuthority()))
                || !(auth.getDetails() instanceof Long id) || id <= 0)
            throw new AccessDeniedException("Conta sem barbeiro vinculado.");
        return id;
    }

    @GetMapping
    public List<ServicoAdminResponseDTO> listar(Authentication auth) {
        return service.listarProprios(escopo(auth)).stream().map(ServicoAdminResponseDTO::fromEntity).toList();
    }

    @PostMapping
    public ResponseEntity<ServicoAdminResponseDTO> criar(@RequestBody Servico dados, Authentication auth) {
        return ResponseEntity.status(HttpStatus.CREATED).body(ServicoAdminResponseDTO.fromEntity(service.criarProprio(dados, escopo(auth))));
    }

    @PutMapping("/{id}")
    public ServicoAdminResponseDTO atualizar(@PathVariable Long id, @RequestBody Servico dados, Authentication auth) {
        return ServicoAdminResponseDTO.fromEntity(service.atualizarProprio(id, dados, escopo(auth)));
    }

    @PatchMapping("/{id}/toggle")
    public ServicoAdminResponseDTO toggle(@PathVariable Long id, Authentication auth) {
        return ServicoAdminResponseDTO.fromEntity(service.toggleProprio(id, escopo(auth)));
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<Void> retirar(@PathVariable Long id, Authentication auth) {
        service.retirarProprio(id, escopo(auth));
        return ResponseEntity.noContent().build();
    }
}
