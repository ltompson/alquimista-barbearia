package com.barbearia.agendamentos.controller;

import com.barbearia.agendamentos.entity.Cliente;
import com.barbearia.agendamentos.dto.ClienteAdminResponseDTO;
import com.barbearia.agendamentos.service.ClienteService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.web.bind.annotation.*;
import java.util.List;

@RestController
@RequestMapping("/api/clientes")
@RequiredArgsConstructor
public class ClienteController {

    private final ClienteService clienteService;

    // O cadastro global é reservado à conta de manutenção, nunca ao ADMIN vinculado.
    private void exigirManutencao(Authentication auth) {
        if (auth == null || !auth.isAuthenticated() || auth.getDetails() != null
                || auth.getAuthorities().stream().noneMatch(a -> "ROLE_ADMIN".equals(a.getAuthority()))) {
            throw new AccessDeniedException("Acesso restrito à manutenção.");
        }
    }

    @GetMapping
    public ResponseEntity<List<ClienteAdminResponseDTO>> listar(Authentication auth) {
        exigirManutencao(auth);
        return ResponseEntity.ok(clienteService.listarTodos().stream()
                .map(ClienteAdminResponseDTO::fromEntity).toList());
    }

    @GetMapping("/{id}")
    public ResponseEntity<ClienteAdminResponseDTO> buscarPorId(@PathVariable Long id, Authentication auth) {
        exigirManutencao(auth);
        return ResponseEntity.ok(ClienteAdminResponseDTO.fromEntity(clienteService.buscarPorId(id)));
    }

    @PostMapping
    public ResponseEntity<ClienteAdminResponseDTO> salvar(@RequestBody Cliente cliente, Authentication auth) {
        exigirManutencao(auth);
        return ResponseEntity.ok(ClienteAdminResponseDTO.fromEntity(clienteService.salvar(cliente)));
    }
}
