
package com.barbearia.agendamentos.controller;

import com.barbearia.agendamentos.entity.Servico;
import com.barbearia.agendamentos.dto.ServicoAdminResponseDTO;
import com.barbearia.agendamentos.dto.ServicoPublicoResponseDTO;
import com.barbearia.agendamentos.service.ServicoService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.security.core.Authentication;
import org.springframework.security.access.AccessDeniedException;

import java.util.List;

@RestController
@RequestMapping("/api/servicos")
@RequiredArgsConstructor
@CrossOrigin(origins = "*")
public class ServicoController {

    private final ServicoService servicoService;

    private void exigirGestaoGlobal(Authentication auth) {
        if (auth == null || !auth.isAuthenticated() || auth.getDetails() != null
                || auth.getAuthorities().stream().noneMatch(a -> "ROLE_ADMIN".equals(a.getAuthority())))
            throw new AccessDeniedException("Utilize o catálogo do seu barbeiro.");
    }

    // Lista somente serviços ativos para a tela pública.
    @GetMapping
    public ResponseEntity<List<ServicoPublicoResponseDTO>> listar() {
        return ResponseEntity.ok(
                servicoService.listarAtivos().stream()
                        .map(ServicoPublicoResponseDTO::fromEntity).toList()
        );
    }

    // Lista todos os serviços para o painel administrativo.
    @GetMapping("/todos")
    public ResponseEntity<List<ServicoAdminResponseDTO>> listarTodos(Authentication auth) {
        exigirGestaoGlobal(auth);
        return ResponseEntity.ok(
                servicoService.listarTodos().stream()
                        .map(ServicoAdminResponseDTO::fromEntity).toList()
        );
    }

    // Busca um serviço específico.
    @GetMapping("/{id}")
    public ResponseEntity<ServicoAdminResponseDTO> buscarPorId(
            @PathVariable Long id, Authentication auth
    ) {
        exigirGestaoGlobal(auth);
        return ResponseEntity.ok(ServicoAdminResponseDTO.fromEntity(servicoService.buscarPorId(id)));
    }

    // Cadastra um serviço.
    @PostMapping
    public ResponseEntity<ServicoAdminResponseDTO> salvar(
            @RequestBody Servico servico, Authentication auth
    ) {
        exigirGestaoGlobal(auth);
        if (servico.getBarbeiroId() == null) throw new IllegalArgumentException("Selecione o barbeiro do serviço.");
        Servico salvo = servicoService.criarProprio(servico, servico.getBarbeiroId());

        return ResponseEntity
                .status(HttpStatus.CREATED)
                .body(ServicoAdminResponseDTO.fromEntity(salvo));
    }

    // Atualiza um serviço.
    @PutMapping("/{id}")
    public ResponseEntity<ServicoAdminResponseDTO> atualizar(
            @PathVariable Long id,
            @RequestBody Servico servico, Authentication auth
    ) {
        exigirGestaoGlobal(auth);
        return ResponseEntity.ok(ServicoAdminResponseDTO.fromEntity(servicoService.atualizar(id, servico)));
    }

    // Ativa ou desativa um serviço.
    @PatchMapping("/{id}/toggle")
    public ResponseEntity<ServicoAdminResponseDTO> toggle(
            @PathVariable Long id, Authentication auth
    ) {
        exigirGestaoGlobal(auth);
        return ResponseEntity.ok(ServicoAdminResponseDTO.fromEntity(servicoService.toggleAtivo(id)));
    }

    // Exclui um serviço.
    @DeleteMapping("/{id}")
    public ResponseEntity<Void> deletar(
            @PathVariable Long id, Authentication auth
    ) {
        exigirGestaoGlobal(auth);
        servicoService.deletar(id);

        return ResponseEntity.noContent().build();
    }
}
