
package com.barbearia.agendamentos.controller;

import com.barbearia.agendamentos.controller.AuthController;
import com.barbearia.agendamentos.entity.Admin;
import com.barbearia.agendamentos.service.AdminService;
import com.barbearia.agendamentos.service.JwtService;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class AuthControllerTest {

    @Mock
    private AdminService adminService;

    @Mock
    private JwtService jwtService;

    @Mock
    private PasswordEncoder passwordEncoder;

    @InjectMocks
    private AuthController authController;

    private Admin criarAdmin(String role, boolean ativo, Long barbeiroId) {
        Admin admin = new Admin();
        admin.setId(1L);
        admin.setNome("Conta de teste");
        admin.setUsuario("usuario.teste");
        admin.setSenha("hash-bcrypt");
        admin.setRole(role);
        admin.setAtivo(ativo);
        admin.setBarbeiroId(barbeiroId);
        return admin;
    }

    private Map<String, String> criarBody(String usuario, String senha) {
        return Map.of("usuario", usuario, "senha", senha);
    }

    @Test
    void deveRealizarLoginComCredenciaisValidas() {
        Admin admin = criarAdmin("ADMIN", true, null);

        when(adminService.buscarPorUsuario("usuario.teste"))
                .thenReturn(admin);
        when(passwordEncoder.matches("senha123", "hash-bcrypt"))
                .thenReturn(true);
        when(jwtService.gerarToken("usuario.teste", "ADMIN", null, "hash-bcrypt"))
                .thenReturn("token-teste");

        ResponseEntity<?> resposta = authController.login(
                criarBody("usuario.teste", "senha123")
        );

        assertEquals(HttpStatus.OK, resposta.getStatusCode());

        @SuppressWarnings("unchecked")
        Map<String, Object> body = (Map<String, Object>) resposta.getBody();

        assertNotNull(body);
        assertEquals("token-teste", body.get("token"));
        assertEquals("ADMIN", body.get("role"));
        assertNull(body.get("barbeiroId"));
    }

    @Test
    void naoDeveRealizarLoginComUsuarioInexistente() {
        when(adminService.buscarPorUsuario("inexistente"))
                .thenThrow(new UsernameNotFoundException("Usuario nao encontrado."));

        ResponseEntity<?> resposta = authController.login(
                criarBody("inexistente", "senha123")
        );

        assertEquals(HttpStatus.UNAUTHORIZED, resposta.getStatusCode());
        assertEquals("Usuario ou senha incorretos.", resposta.getBody());

        verifyNoInteractions(passwordEncoder, jwtService);
    }

    @Test
    void naoDeveRealizarLoginComSenhaIncorreta() {
        Admin admin = criarAdmin("ADMIN", true, null);

        when(adminService.buscarPorUsuario("usuario.teste"))
                .thenReturn(admin);
        when(passwordEncoder.matches("senhaErrada", "hash-bcrypt"))
                .thenReturn(false);

        ResponseEntity<?> resposta = authController.login(
                criarBody("usuario.teste", "senhaErrada")
        );

        assertEquals(HttpStatus.UNAUTHORIZED, resposta.getStatusCode());
        assertEquals("Usuario ou senha incorretos.", resposta.getBody());

        verifyNoInteractions(jwtService);
    }

    @Test
    void naoDeveRealizarLoginComContaInativa() {
        Admin admin = criarAdmin("ADMIN", false, null);

        when(adminService.buscarPorUsuario("usuario.teste"))
                .thenReturn(admin);

        ResponseEntity<?> resposta = authController.login(
                criarBody("usuario.teste", "senha123")
        );

        assertEquals(HttpStatus.FORBIDDEN, resposta.getStatusCode());

        verifyNoInteractions(passwordEncoder, jwtService);
    }

    @Test
    void naoDeveRealizarLoginComPerfilInvalido() {
        Admin admin = criarAdmin("SUPERVISOR", true, null);

        when(adminService.buscarPorUsuario("usuario.teste"))
                .thenReturn(admin);
        when(passwordEncoder.matches("senha123", "hash-bcrypt"))
                .thenReturn(true);

        ResponseEntity<?> resposta = authController.login(
                criarBody("usuario.teste", "senha123")
        );

        assertEquals(HttpStatus.FORBIDDEN, resposta.getStatusCode());

        verifyNoInteractions(jwtService);
    }

    @Test
    void naoDeveRealizarLoginComFuncionarioSemBarbeiro() {
        Admin admin = criarAdmin("FUNCIONARIO", true, null);

        when(adminService.buscarPorUsuario("usuario.teste"))
                .thenReturn(admin);
        when(passwordEncoder.matches("senha123", "hash-bcrypt"))
                .thenReturn(true);

        ResponseEntity<?> resposta = authController.login(
                criarBody("usuario.teste", "senha123")
        );

        assertEquals(HttpStatus.FORBIDDEN, resposta.getStatusCode());

        verifyNoInteractions(jwtService);
    }

    @Test
    void naoDeveRealizarLoginSemBody() {
        ResponseEntity<?> resposta = authController.login(null);

        assertEquals(HttpStatus.BAD_REQUEST, resposta.getStatusCode());
        assertEquals("Dados de login obrigatorios.", resposta.getBody());

        verifyNoInteractions(adminService, passwordEncoder, jwtService);
    }

    @Test
    void naoDeveRealizarLoginComDadosIncompletos() {
        ResponseEntity<?> resposta = authController.login(
                criarBody("usuario.teste", " ")
        );

        assertEquals(HttpStatus.BAD_REQUEST, resposta.getStatusCode());
        assertEquals("Usuario e senha obrigatorios.", resposta.getBody());

        verifyNoInteractions(adminService, passwordEncoder, jwtService);
    }
}
