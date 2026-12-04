
package com.barbearia.agendamentos.config;

import com.barbearia.agendamentos.entity.Admin;
import com.barbearia.agendamentos.entity.DiaDisponivel;
import com.barbearia.agendamentos.repository.AdminRepository;
import com.barbearia.agendamentos.service.DiaDisponivelService;
import com.barbearia.agendamentos.service.JwtService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import java.time.LocalDate;
import java.util.Optional;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(controllers = com.barbearia.agendamentos.controller.DiaDisponivelController.class)
@Import({SecurityConfig.class, JwtFilter.class})
class DiaDisponivelControllerAcessoTest {

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private JwtService jwtService;

    @MockitoBean
    private AdminRepository adminRepository;

    @MockitoBean
    private DiaDisponivelService diaDisponivelService;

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

    private String jsonDisponibilidade() {
        return """
                {
                    "data": "2099-05-20",
                    "horario": "09:00:00",
                    "barbeiroId": 5,
                    "motivo": "Disponibilidade de teste"
                }
                """;
    }

    private DiaDisponivel criarDisponibilidade() {
        DiaDisponivel dia = new DiaDisponivel();
        dia.setId(1L);
        dia.setData(LocalDate.of(2099, 5, 20));
        dia.setHorario(java.time.LocalTime.of(9, 0));
        dia.setBarbeiroId(5L);
        dia.setMotivo("Disponibilidade de teste");
        return dia;
    }

    @Test
    void funcionarioEncaminhaCadastroAoServiceComIdentidade() throws Exception {
        when(diaDisponivelService.criar(any(DiaDisponivel.class), eq("funcionario"))).thenReturn(criarDisponibilidade());
        mockMvc.perform(post("/api/dias-disponiveis")
                        .header("Authorization", "Bearer token-funcionario")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(jsonDisponibilidade()))
                .andExpect(status().isOk());
        verify(diaDisponivelService).criar(any(DiaDisponivel.class), eq("funcionario"));
    }


    @Test
    void funcionarioEncaminhaExclusaoAoServiceComIdentidade() throws Exception {
        mockMvc.perform(delete("/api/dias-disponiveis/1")
                        .header("Authorization", "Bearer token-funcionario"))
                .andExpect(status().isOk());
        verify(diaDisponivelService).deletar(1L, "funcionario");
    }


    @Test
    void usuarioNaoAutenticadoNaoPodeCadastrarDisponibilidade()
            throws Exception {

        mockMvc.perform(post("/api/dias-disponiveis")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(jsonDisponibilidade()))
                .andExpect(status().isForbidden());

        verifyNoInteractions(diaDisponivelService);
    }

    @Test
    void usuarioNaoAutenticadoNaoPodeExcluirDisponibilidade()
            throws Exception {

        mockMvc.perform(delete("/api/dias-disponiveis/1"))
                .andExpect(status().isForbidden());

        verifyNoInteractions(diaDisponivelService);
    }

    @Test
    void administradorPodeCadastrarDisponibilidade() throws Exception {
        when(diaDisponivelService.criar(
                any(DiaDisponivel.class),
                eq("admin")
        )).thenReturn(criarDisponibilidade());

        mockMvc.perform(post("/api/dias-disponiveis")
                        .header("Authorization", "Bearer token-admin")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(jsonDisponibilidade()))
                .andExpect(status().isOk());

        verify(diaDisponivelService).criar(
                any(DiaDisponivel.class),
                eq("admin")
        );
    }

    @Test
    void administradorPodeExcluirDisponibilidade() throws Exception {
        doNothing().when(diaDisponivelService).deletar(1L, "admin");

        mockMvc.perform(delete("/api/dias-disponiveis/1")
                        .header("Authorization", "Bearer token-admin"))
                .andExpect(status().isOk());

        verify(diaDisponivelService).deletar(1L, "admin");
    }
}
