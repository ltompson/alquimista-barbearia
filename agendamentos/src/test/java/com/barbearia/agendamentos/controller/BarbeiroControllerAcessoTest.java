
package com.barbearia.agendamentos.controller;

import com.barbearia.agendamentos.config.JwtFilter;
import com.barbearia.agendamentos.config.SecurityConfig;
import com.barbearia.agendamentos.dto.BarbeiroAdminResponseDTO;
import com.barbearia.agendamentos.dto.BarbeiroAtualizacaoDTO;
import com.barbearia.agendamentos.dto.BarbeiroCadastroDTO;
import com.barbearia.agendamentos.entity.Admin;
import com.barbearia.agendamentos.entity.Barbeiro;
import com.barbearia.agendamentos.repository.AdminRepository;
import com.barbearia.agendamentos.service.BarbeiroService;
import com.barbearia.agendamentos.service.JwtService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import java.util.List;
import java.util.Optional;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(controllers = BarbeiroController.class)
@Import({SecurityConfig.class, JwtFilter.class})
class BarbeiroControllerAcessoTest {

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private JwtService jwtService;

    @MockitoBean
    private AdminRepository adminRepository;

    @MockitoBean
    private BarbeiroService barbeiroService;

    @BeforeEach
    void configurarContaEJwt() {
        configurarFuncionario();
        configurarAdministrador();
    }

    @Test
    void funcionarioPodeConsultarSeuBarbeiroSemDadosPrivados() throws Exception {
        Barbeiro barbeiro = barbeiro(5L, true);

        when(barbeiroService.buscarPorIdPermitido(5L, "funcionario"))
                .thenReturn(barbeiro);

        mockMvc.perform(get("/api/barbeiros/5")
                        .header("Authorization", "Bearer token-funcionario"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(5))
                .andExpect(jsonPath("$.nome").value("Carlos Silva"))
                .andExpect(jsonPath("$.telefone").doesNotExist())
                .andExpect(jsonPath("$.ativo").doesNotExist());
    }

    @Test
    void funcionarioNaoPodeConsultarOutroBarbeiro() throws Exception {
        when(barbeiroService.buscarPorIdPermitido(8L, "funcionario"))
                .thenThrow(new AccessDeniedException("Acesso negado"));

        mockMvc.perform(get("/api/barbeiros/8")
                        .header("Authorization", "Bearer token-funcionario"))
                .andExpect(status().isForbidden());
    }

    @Test
    void funcionarioNaoPodeListarTodosOsBarbeiros() throws Exception {
        mockMvc.perform(get("/api/barbeiros/todos")
                        .header("Authorization", "Bearer token-funcionario"))
                .andExpect(status().isForbidden());

        verifyNoInteractions(barbeiroService);
    }

    @Test
    void consultaPublicaListaSomenteDadosPublicos() throws Exception {
        when(barbeiroService.listarAtivos())
                .thenReturn(List.of(barbeiro(5L, true)));

        mockMvc.perform(get("/api/barbeiros"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].id").value(5))
                .andExpect(jsonPath("$[0].nome").value("Carlos Silva"))
                .andExpect(jsonPath("$[0].telefone").doesNotExist())
                .andExpect(jsonPath("$[0].ativo").doesNotExist());

        verify(barbeiroService).listarAtivos();
    }

    @Test
    void funcionarioNaoPodeCadastrarBarbeiro() throws Exception {
        mockMvc.perform(post("/api/barbeiros")
                        .header("Authorization", "Bearer token-funcionario")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                    "nome": "Carlos Silva",
                                    "telefone": "86999999999",
                                    "ativo": true
                                }
                                """))
                .andExpect(status().isForbidden());

        verifyNoInteractions(barbeiroService);
    }

    @Test
    void funcionarioNaoPodeAtualizarBarbeiro() throws Exception {
        mockMvc.perform(put("/api/barbeiros/5")
                        .header("Authorization", "Bearer token-funcionario")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                    "nome": "Carlos Atualizado",
                                    "telefone": "86988888888",
                                    "ativo": true
                                }
                                """))
                .andExpect(status().isForbidden());

        verifyNoInteractions(barbeiroService);
    }

    @Test
    void funcionarioNaoPodeAlterarEstadoDoBarbeiro() throws Exception {
        mockMvc.perform(patch("/api/barbeiros/5/toggle")
                        .header("Authorization", "Bearer token-funcionario"))
                .andExpect(status().isForbidden());

        verifyNoInteractions(barbeiroService);
    }

    @Test
    void funcionarioNaoPodeExcluirBarbeiro() throws Exception {
        mockMvc.perform(delete("/api/barbeiros/5")
                        .header("Authorization", "Bearer token-funcionario"))
                .andExpect(status().isForbidden());

        verifyNoInteractions(barbeiroService);
    }

    @Test
    void administradorPodeListarTodosOsBarbeiros() throws Exception {
        when(barbeiroService.listarTodos())
                .thenReturn(List.of(barbeiro(5L, true)));

        mockMvc.perform(get("/api/barbeiros/todos")
                        .header("Authorization", "Bearer token-admin"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].id").value(5))
                .andExpect(jsonPath("$[0].nome").value("Carlos Silva"))
                .andExpect(jsonPath("$[0].telefone").value("86999999999"))
                .andExpect(jsonPath("$[0].ativo").value(true));

        verify(barbeiroService).listarTodos();
    }

    @Test
    void administradorPodeCadastrarBarbeiroComDto() throws Exception {
        Barbeiro salvo = barbeiro(5L, false);

        when(barbeiroService.salvar(any(BarbeiroCadastroDTO.class)))
                .thenReturn(salvo);

        mockMvc.perform(post("/api/barbeiros")
                        .header("Authorization", "Bearer token-admin")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                    "nome": "Carlos Silva",
                                    "telefone": "86999999999",
                                    "ativo": false
                                }
                                """))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.id").value(5))
                .andExpect(jsonPath("$.nome").value("Carlos Silva"))
                .andExpect(jsonPath("$.telefone").value("86999999999"))
                .andExpect(jsonPath("$.ativo").value(false));

        verify(barbeiroService).salvar(
                new BarbeiroCadastroDTO(
                        "Carlos Silva",
                        "86999999999",
                        false
                )
        );
    }

    @Test
    void administradorPodeAtualizarBarbeiroComDto() throws Exception {
        Barbeiro atualizado = barbeiro(5L, true);
        atualizado.setNome("Carlos Atualizado");

        when(barbeiroService.atualizar(
                eq(5L),
                any(BarbeiroAtualizacaoDTO.class)
        )).thenReturn(atualizado);

        mockMvc.perform(put("/api/barbeiros/5")
                        .header("Authorization", "Bearer token-admin")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                    "nome": "Carlos Atualizado",
                                    "telefone": "86999999999",
                                    "ativo": true
                                }
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(5))
                .andExpect(jsonPath("$.nome").value("Carlos Atualizado"))
                .andExpect(jsonPath("$.ativo").value(true));

        verify(barbeiroService).atualizar(
                eq(5L),
                eq(new BarbeiroAtualizacaoDTO(
                        "Carlos Atualizado",
                        "86999999999",
                        true
                ))
        );
    }

    @Test
    void administradorPodeAlterarEstadoDoBarbeiro() throws Exception {
        Barbeiro barbeiro = barbeiro(5L, false);

        when(barbeiroService.toggleAtivo(5L))
                .thenReturn(barbeiro);

        mockMvc.perform(patch("/api/barbeiros/5/toggle")
                        .header("Authorization", "Bearer token-admin"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(5))
                .andExpect(jsonPath("$.ativo").value(false));

        verify(barbeiroService).toggleAtivo(5L);
    }

    @Test
    void administradorPodeExcluirBarbeiro() throws Exception {
        mockMvc.perform(delete("/api/barbeiros/5")
                        .header("Authorization", "Bearer token-admin"))
                .andExpect(status().isNoContent());

        verify(barbeiroService).deletar(5L);
    }

    @Test
    void usuarioAnonimoNaoPodeCadastrarBarbeiro() throws Exception {
        mockMvc.perform(post("/api/barbeiros")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                    "nome": "Carlos Silva",
                                    "telefone": "86999999999",
                                    "ativo": true
                                }
                                """))
                .andExpect(status().isForbidden());

        verifyNoInteractions(barbeiroService);
    }

    private void configurarFuncionario() {
        when(jwtService.validarVinculoSenha("token-funcionario", null)).thenReturn(true);
        when(jwtService.validarToken("token-funcionario"))
                .thenReturn(true);
        when(jwtService.extrairUsuario("token-funcionario"))
                .thenReturn("funcionario");
        when(jwtService.extrairRole("token-funcionario"))
                .thenReturn("FUNCIONARIO");
        when(jwtService.extrairBarbeiroId("token-funcionario"))
                .thenReturn(5L);

        Admin funcionario = new Admin();
        funcionario.setUsuario("funcionario");
        funcionario.setRole("FUNCIONARIO");
        funcionario.setBarbeiroId(5L);
        funcionario.setAtivo(true);

        when(adminRepository.findByUsuario("funcionario"))
                .thenReturn(Optional.of(funcionario));
    }

    private void configurarAdministrador() {
        when(jwtService.validarVinculoSenha("token-admin", null)).thenReturn(true);
        when(jwtService.validarToken("token-admin"))
                .thenReturn(true);
        when(jwtService.extrairUsuario("token-admin"))
                .thenReturn("admin");
        when(jwtService.extrairRole("token-admin"))
                .thenReturn("ADMIN");
        when(jwtService.extrairBarbeiroId("token-admin"))
                .thenReturn(null);

        Admin administrador = new Admin();
        administrador.setUsuario("admin");
        administrador.setRole("ADMIN");
        administrador.setBarbeiroId(null);
        administrador.setAtivo(true);

        when(adminRepository.findByUsuario("admin"))
                .thenReturn(Optional.of(administrador));
    }

    private Barbeiro barbeiro(Long id, boolean ativo) {
        Barbeiro barbeiro = new Barbeiro();
        barbeiro.setId(id);
        barbeiro.setNome("Carlos Silva");
        barbeiro.setTelefone("86999999999");
        barbeiro.setAtivo(ativo);
        return barbeiro;
    }
}
