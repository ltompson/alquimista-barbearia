package com.barbearia.agendamentos.controller;

import com.barbearia.agendamentos.dto.AdminResponseDTO;
import com.barbearia.agendamentos.service.ContaService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.CacheControl;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.security.Principal;
import java.util.Map;

@RestController
@RequestMapping("/api/auth")
@RequiredArgsConstructor
public class ContaController {
    private final ContaService contas;

    @PostMapping("/conta/senha")
    public ResponseEntity<Void> alterarSenha(Principal principal, @RequestBody Map<String, String> dados) {
        contas.alterarSenha(principal.getName(), dados.get("senhaAtual"), dados.get("novaSenha"));
        return ResponseEntity.noContent().build();
    }

    @PostMapping("/conta/recuperacao")
    public ResponseEntity<Map<String, String>> gerarCodigo(Principal principal, @RequestBody Map<String, String> dados) {
        String codigo = contas.gerarCodigo(principal.getName(), dados.get("senhaAtual"));
        return ResponseEntity.ok().cacheControl(CacheControl.noStore()).body(Map.of("codigo", codigo));
    }

    @PostMapping("/recuperar-senha")
    public ResponseEntity<Void> recuperarSenha(@RequestBody Map<String, String> dados) {
        contas.recuperarSenha(dados.get("usuario"), dados.get("codigo"), dados.get("novaSenha"));
        return ResponseEntity.noContent().build();
    }

    @PostMapping("/conta/administradores")
    public ResponseEntity<AdminResponseDTO> criarAdministrador(Principal principal, @RequestBody Map<String, String> dados) {
        return ResponseEntity.ok().cacheControl(CacheControl.noStore()).body(AdminResponseDTO.fromEntity(
                contas.criarAdministrador(principal.getName(), dados.get("senhaAtual"),
                        dados.get("nome"), dados.get("usuario"), dados.get("senha"))));
    }
}
