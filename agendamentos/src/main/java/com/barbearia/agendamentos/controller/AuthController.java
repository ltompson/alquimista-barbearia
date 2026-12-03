package com.barbearia.agendamentos.controller;

import com.barbearia.agendamentos.entity.Admin;
import com.barbearia.agendamentos.service.AdminService;
import com.barbearia.agendamentos.service.JwtService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.web.bind.annotation.*;

import java.util.HashMap;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

@RestController
@RequestMapping("/api/auth")
@RequiredArgsConstructor
public class AuthController {

    private final AdminService adminService;
    private final JwtService jwtService;
    private final PasswordEncoder passwordEncoder;

    private static final Set<String> ROLES_PERMITIDAS =
            Set.of("ADMIN", "FUNCIONARIO");

    @PostMapping("/login")
    public ResponseEntity<?> login(
            @RequestBody(required = false) Map<String, String> body
    ) {

        if (body == null) {
            return ResponseEntity.badRequest()
                    .body("Dados de login obrigatorios.");
        }

        String usuario = body.get("usuario");
        String senha = body.get("senha");

        if (usuario == null || usuario.isBlank()
                || senha == null || senha.isBlank()) {
            return ResponseEntity.badRequest()
                    .body("Usuario e senha obrigatorios.");
        }

        Admin admin;

        try {
            admin = adminService.buscarPorUsuario(usuario.trim());
        } catch (UsernameNotFoundException e) {
            return ResponseEntity.status(401)
                    .body("Usuario ou senha incorretos.");
        }

        if (!Boolean.TRUE.equals(admin.getAtivo())) {
            return ResponseEntity.status(403)
                    .body("Acesso suspenso. Entre em contato com o administrador.");
        }

        if (admin.getSenha() == null
                || !passwordEncoder.matches(senha, admin.getSenha())) {
            return ResponseEntity.status(401)
                    .body("Usuario ou senha incorretos.");
        }

        String role = admin.getRole();

        if (role == null || role.isBlank()) {
            return ResponseEntity.status(403)
                    .body("Perfil de acesso invalido.");
        }

        String roleNormalizada = role.trim().toUpperCase(Locale.ROOT);

        if (!ROLES_PERMITIDAS.contains(roleNormalizada)) {
            return ResponseEntity.status(403)
                    .body("Perfil de acesso invalido.");
        }

        Long barbeiroId = admin.getBarbeiroId();

        if ("FUNCIONARIO".equals(roleNormalizada)
                && barbeiroId == null) {
            return ResponseEntity.status(403)
                    .body("Funcionario sem barbeiro associado.");
        }

        String token = jwtService.gerarToken(
                admin.getUsuario(),
                roleNormalizada,
                barbeiroId,
                admin.getSenha()
        );

        Map<String, Object> resposta = new HashMap<>();
        resposta.put("token", token);
        resposta.put("role", roleNormalizada);
        resposta.put("barbeiroId", barbeiroId);

        return ResponseEntity.ok(resposta);
    }
}
