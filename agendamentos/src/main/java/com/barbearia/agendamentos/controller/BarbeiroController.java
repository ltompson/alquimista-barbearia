
package com.barbearia.agendamentos.controller;

import com.barbearia.agendamentos.dto.BarbeiroAdminResponseDTO;
import com.barbearia.agendamentos.dto.BarbeiroAtualizacaoDTO;
import com.barbearia.agendamentos.dto.BarbeiroCadastroDTO;
import com.barbearia.agendamentos.dto.BarbeiroPublicoResponseDTO;
import com.barbearia.agendamentos.entity.Barbeiro;
import com.barbearia.agendamentos.service.BarbeiroService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/barbeiros")
@RequiredArgsConstructor
public class BarbeiroController {

    private final BarbeiroService barbeiroService;

    // Apenas barbeiros ativos — tela pública de agendamento.
    @GetMapping
    public ResponseEntity<List<BarbeiroPublicoResponseDTO>> listar() {
        return ResponseEntity.ok(
                barbeiroService.listarAtivos()
                        .stream()
                        .map(BarbeiroPublicoResponseDTO::fromEntity)
                        .toList()
        );
    }

    // Todos os barbeiros — painel administrativo.
    @GetMapping("/todos")
    public ResponseEntity<List<BarbeiroAdminResponseDTO>> listarTodos() {
        return ResponseEntity.ok(
                barbeiroService.listarTodos()
                        .stream()
                        .map(BarbeiroAdminResponseDTO::fromEntity)
                        .toList()
        );
    }

    @GetMapping("/{id}")
    public ResponseEntity<?> buscarPorId(
            @PathVariable Long id,
            Authentication authentication
    ) {
        Barbeiro barbeiro = barbeiroService.buscarPorIdPermitido(
                id,
                authentication.getName()
        );

        boolean administrador = authentication.getAuthorities()
                .stream()
                .anyMatch(authority ->
                        "ROLE_ADMIN".equals(authority.getAuthority())
                );

        if (administrador) {
            return ResponseEntity.ok(
                    BarbeiroAdminResponseDTO.fromEntity(barbeiro)
            );
        }

        return ResponseEntity.ok(
                BarbeiroPublicoResponseDTO.fromEntity(barbeiro)
        );
    }

    @PostMapping
    public ResponseEntity<BarbeiroAdminResponseDTO> salvar(
            @RequestBody BarbeiroCadastroDTO dados
    ) {
        Barbeiro barbeiro = barbeiroService.salvar(dados);

        return ResponseEntity.status(HttpStatus.CREATED)
                .body(BarbeiroAdminResponseDTO.fromEntity(barbeiro));
    }

    @PutMapping("/{id}")
    public ResponseEntity<BarbeiroAdminResponseDTO> atualizar(
            @PathVariable Long id,
            @RequestBody BarbeiroAtualizacaoDTO dados
    ) {
        Barbeiro barbeiro = barbeiroService.atualizar(id, dados);

        return ResponseEntity.ok(
                BarbeiroAdminResponseDTO.fromEntity(barbeiro)
        );
    }

    @PatchMapping("/{id}/toggle")
    public ResponseEntity<BarbeiroAdminResponseDTO> toggle(
            @PathVariable Long id
    ) {
        Barbeiro barbeiro = barbeiroService.toggleAtivo(id);

        return ResponseEntity.ok(
                BarbeiroAdminResponseDTO.fromEntity(barbeiro)
        );
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<Void> deletar(@PathVariable Long id) {
        barbeiroService.deletar(id);
        return ResponseEntity.noContent().build();
    }
}
