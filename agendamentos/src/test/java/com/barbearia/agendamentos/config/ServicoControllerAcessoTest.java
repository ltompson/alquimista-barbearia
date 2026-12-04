
package com.barbearia.agendamentos.config;

import com.barbearia.agendamentos.entity.Admin;
import com.barbearia.agendamentos.entity.Servico;
import com.barbearia.agendamentos.repository.AdminRepository;
import com.barbearia.agendamentos.service.JwtService;
import com.barbearia.agendamentos.service.ServicoService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import java.math.BigDecimal;
import java.util.Optional;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(controllers = com.barbearia.agendamentos.controller.ServicoController.class)
@Import({SecurityConfig.class, JwtFilter.class})
class ServicoControllerAcessoTest {

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private JwtService jwtService;

    @MockitoBean
    private AdminRepository adminRepository;

    @MockitoBean
    private ServicoService servicoService;

    @BeforeEach
    void configurarContasETokens() {
        when(jwtService.validarVinculoSenha("token-funcionario", null)).thenReturn(true);
        when(jwtService.validarToken("token-funcionario")).thenReturn(true);
        when(jwtService.extrairUsuario("token-funcionario"))
                .thenReturn("funcionario");
        when(jwtService.extrairRole("token-funcionario"))
                .thenReturn("FUNCIONARIO");
        when(jwtService.extrairBarbeiroId("token-funcionario"))
                .thenReturn(5L);

        when(jwtService.validarVinculoSenha("token-admin", null)).thenReturn(true);
        when(jwtService.validarToken("token-admin")).thenReturn(true);
        when(jwtService.extrairUsuario("token-admin"))
                .thenReturn("admin");
        when(jwtService.extrairRole("token-admin"))
                .thenReturn("ADMIN");
        when(jwtService.extrairBarbeiroId("token-admin"))
                .thenReturn(null);

        Admin funcionario = new Admin();
        funcionario.setUsuario("funcionario");
        funcionario.setRole("FUNCIONARIO");
        funcionario.setBarbeiroId(5L);
        funcionario.setAtivo(true);

        Admin admin = new Admin();
        admin.setUsuario("admin");
        admin.setRole("ADMIN");
        admin.setAtivo(true);

        lenient().when(adminRepository.findByUsuario("funcionario"))
                .thenReturn(Optional.of(funcionario));

        lenient().when(adminRepository.findByUsuario("admin"))
                .thenReturn(Optional.of(admin));
    }

    private String jsonServico() {
        return """
                {
                    "nome": "Corte de cabelo",
                    "preco": 35.00,
                    "duracaoMinutos": 30,
                    "barbeiroId": 5,
                    "ativo": true
                }
                """;
    }

    private Servico criarServico() {
        Servico servico = new Servico();
        servico.setId(1L);
        servico.setNome("Corte de cabelo");
        servico.setPreco(new BigDecimal("35.00"));
        servico.setDuracaoMinutos(30);
        servico.setAtivo(true);
        return servico;
    }

    @Test
    void funcionarioNaoPodeCadastrarServico() throws Exception {
        mockMvc.perform(post("/api/servicos")
                        .header("Authorization", "Bearer token-funcionario")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(jsonServico()))
                .andExpect(status().isForbidden());

        verifyNoInteractions(servicoService);
    }

    @Test
    void funcionarioNaoPodeAtualizarServico() throws Exception {
        mockMvc.perform(put("/api/servicos/1")
                        .header("Authorization", "Bearer token-funcionario")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(jsonServico()))
                .andExpect(status().isForbidden());

        verifyNoInteractions(servicoService);
    }

    @Test
    void funcionarioNaoPodeAlterarStatusDoServico() throws Exception {
        mockMvc.perform(patch("/api/servicos/1/toggle")
                        .header("Authorization", "Bearer token-funcionario"))
                .andExpect(status().isForbidden());

        verifyNoInteractions(servicoService);
    }

    @Test
    void funcionarioNaoPodeExcluirServico() throws Exception {
        mockMvc.perform(delete("/api/servicos/1")
                        .header("Authorization", "Bearer token-funcionario"))
                .andExpect(status().isForbidden());

        verifyNoInteractions(servicoService);
    }

    @Test
    void usuarioNaoAutenticadoNaoPodeCadastrarServico() throws Exception {
        mockMvc.perform(post("/api/servicos")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(jsonServico()))
                .andExpect(status().isForbidden());

        verifyNoInteractions(servicoService);
    }

    @Test
    void administradorPodeCadastrarServico() throws Exception {
        when(servicoService.criarProprio(any(Servico.class), eq(5L)))
                .thenAnswer(invocacao -> invocacao.getArgument(0));

        mockMvc.perform(post("/api/servicos")
                        .header("Authorization", "Bearer token-admin")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(jsonServico()))
                .andExpect(status().isCreated());

        verify(servicoService).criarProprio(any(Servico.class), eq(5L));
    }

    @Test
    void administradorPodeAtualizarServico() throws Exception {
        when(servicoService.atualizar(eq(1L), any(Servico.class)))
                .thenReturn(criarServico());

        mockMvc.perform(put("/api/servicos/1")
                        .header("Authorization", "Bearer token-admin")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(jsonServico()))
                .andExpect(status().isOk());

        verify(servicoService).atualizar(eq(1L), any(Servico.class));
    }

    @Test
    void administradorPodeAlterarStatusDoServico() throws Exception {
        when(servicoService.toggleAtivo(1L))
                .thenReturn(criarServico());

        mockMvc.perform(patch("/api/servicos/1/toggle")
                        .header("Authorization", "Bearer token-admin"))
                .andExpect(status().isOk());

        verify(servicoService).toggleAtivo(1L);
    }

    @Test
    void administradorPodeExcluirServico() throws Exception {
        doNothing().when(servicoService).deletar(1L);

        mockMvc.perform(delete("/api/servicos/1")
                        .header("Authorization", "Bearer token-admin"))
                .andExpect(status().isNoContent());

        verify(servicoService).deletar(1L);
    }
}
