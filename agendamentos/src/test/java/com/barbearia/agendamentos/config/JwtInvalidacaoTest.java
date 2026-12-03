package com.barbearia.agendamentos.config;

import com.barbearia.agendamentos.entity.Admin;
import com.barbearia.agendamentos.repository.AdminRepository;
import com.barbearia.agendamentos.service.JwtService;
import jakarta.servlet.ServletException;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.mock.web.MockFilterChain;
import org.springframework.security.core.context.SecurityContextHolder;

import java.io.IOException;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.mockito.Mockito.when;
import static org.mockito.Mockito.mock;

class JwtInvalidacaoTest {

    private final JwtService jwtService = mock(JwtService.class);
    private final AdminRepository adminRepository = mock(AdminRepository.class);
    private final JwtFilter jwtFilter = new JwtFilter(jwtService, adminRepository);

    @AfterEach
    void limparContexto() {
        SecurityContextHolder.clearContext();
    }

    @Test
    void tokenDeContaDesativadaNaoAutentica() throws Exception {
        configurarToken("FUNCIONARIO", 4L, conta(false, "FUNCIONARIO", 4L));

        executarFiltro();

        assertNull(SecurityContextHolder.getContext().getAuthentication());
    }

    @Test
    void tokenAntigoNaoAutenticaDepoisDeAlteracaoDePapel() throws Exception {
        configurarToken("ADMIN", null, conta(true, "FUNCIONARIO", 4L));

        executarFiltro();

        assertNull(SecurityContextHolder.getContext().getAuthentication());
    }

    @Test
    void tokenAntigoNaoAutenticaDepoisDeAlteracaoDoBarbeiroAssociado() throws Exception {
        configurarToken("FUNCIONARIO", 4L, conta(true, "FUNCIONARIO", 9L));

        executarFiltro();

        assertNull(SecurityContextHolder.getContext().getAuthentication());
    }

    @Test
    void tokenComContaAtivaEPapelAtualContinuaAutenticando() throws Exception {
        configurarToken("FUNCIONARIO", 4L, conta(true, "FUNCIONARIO", 4L));

        executarFiltro();

        assertNotNull(SecurityContextHolder.getContext().getAuthentication());
    }

    private void configurarToken(String roleToken, Long barbeiroToken, Admin contaAtual) {
        when(jwtService.validarToken("token-valido")).thenReturn(true);
        when(jwtService.extrairUsuario("token-valido")).thenReturn("funcionario");
        when(jwtService.extrairRole("token-valido")).thenReturn(roleToken);
        when(jwtService.extrairBarbeiroId("token-valido")).thenReturn(barbeiroToken);
        when(adminRepository.findByUsuario("funcionario")).thenReturn(Optional.of(contaAtual));
        when(jwtService.validarVinculoSenha("token-valido", contaAtual.getSenha())).thenReturn(true);
    }

    private void executarFiltro() throws ServletException, IOException {
        MockHttpServletRequest request = new MockHttpServletRequest();
        request.addHeader("Authorization", "Bearer token-valido");
        jwtFilter.doFilter(request, new MockHttpServletResponse(), new MockFilterChain());
    }

    private Admin conta(boolean ativo, String role, Long barbeiroId) {
        Admin admin = new Admin();
        admin.setUsuario("funcionario");
        admin.setAtivo(ativo);
        admin.setRole(role);
        admin.setBarbeiroId(barbeiroId);
        return admin;
    }
}
