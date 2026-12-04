package com.barbearia.agendamentos.config;

import com.barbearia.agendamentos.entity.Cliente;
import com.barbearia.agendamentos.entity.Admin;
import com.barbearia.agendamentos.repository.AdminRepository;
import com.barbearia.agendamentos.service.ClienteService;
import com.barbearia.agendamentos.service.JwtService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import java.util.List;

import static org.mockito.Mockito.when;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import org.springframework.http.MediaType;
import static org.mockito.Mockito.lenient;
import java.util.Optional;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(controllers = com.barbearia.agendamentos.controller.ClienteController.class)
@Import({SecurityConfig.class, JwtFilter.class})
class FuncionarioAcessoTest {

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private JwtService jwtService;

    @MockitoBean
    private ClienteService clienteService;

    @MockitoBean
    private AdminRepository adminRepository;

    @BeforeEach
    void configurarTokensDeTeste() {
        when(jwtService.validarVinculoSenha("token-funcionario", null)).thenReturn(true);
        when(jwtService.validarToken("token-funcionario")).thenReturn(true);
        when(jwtService.extrairUsuario("token-funcionario"))
                .thenReturn("funcionario");
        when(jwtService.extrairRole("token-funcionario"))
                .thenReturn("FUNCIONARIO");
        when(jwtService.extrairBarbeiroId("token-funcionario"))
                .thenReturn(1L);

        when(jwtService.validarVinculoSenha("token-admin", null)).thenReturn(true);
        when(jwtService.validarToken("token-admin")).thenReturn(true);
        when(jwtService.extrairUsuario("token-admin")).thenReturn("admin");
        when(jwtService.extrairRole("token-admin")).thenReturn("ADMIN");
        when(jwtService.extrairBarbeiroId("token-admin")).thenReturn(null);

        when(jwtService.validarVinculoSenha("token-admin-vinculado", null)).thenReturn(true);
        when(jwtService.validarToken("token-admin-vinculado")).thenReturn(true);
        when(jwtService.extrairUsuario("token-admin-vinculado")).thenReturn("admin-vinculado");
        when(jwtService.extrairRole("token-admin-vinculado")).thenReturn("ADMIN");
        when(jwtService.extrairBarbeiroId("token-admin-vinculado")).thenReturn(2L);
        Admin vinculado = new Admin();
        vinculado.setUsuario("admin-vinculado");
        vinculado.setRole("ADMIN");
        vinculado.setBarbeiroId(2L);
        vinculado.setAtivo(true);
        lenient().when(adminRepository.findByUsuario("admin-vinculado")).thenReturn(Optional.of(vinculado));

        Admin funcionario = new Admin();
        funcionario.setUsuario("funcionario");
        funcionario.setRole("FUNCIONARIO");
        funcionario.setBarbeiroId(1L);
        funcionario.setAtivo(true);
        lenient().when(adminRepository.findByUsuario("funcionario"))
                .thenReturn(Optional.of(funcionario));
        Admin admin = new Admin();
        admin.setUsuario("admin");
        admin.setRole("ADMIN");
        admin.setAtivo(true);
        lenient().when(adminRepository.findByUsuario("admin"))
                .thenReturn(Optional.of(admin));
    }

    @Test
    void funcionarioNaoPodeListarTodosOsClientes() throws Exception {
        mockMvc.perform(get("/api/clientes")
                        .header("Authorization", "Bearer token-funcionario"))
                .andExpect(status().isForbidden());
    }

    @Test
    void administradorVinculadoNaoPodeAcessarCadastroGlobal() throws Exception {
        String token = "Bearer token-admin-vinculado";
        mockMvc.perform(get("/api/clientes").header("Authorization", token))
                .andExpect(status().isForbidden());
        mockMvc.perform(get("/api/clientes/10").header("Authorization", token))
                .andExpect(status().isForbidden());
        mockMvc.perform(post("/api/clientes").header("Authorization", token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"nome\":\"Cliente fictício\",\"telefone\":\"11999990000\"}"))
                .andExpect(status().isForbidden());
        verifyNoInteractions(clienteService);
    }

    @Test
    void administradorPodeListarClientes() throws Exception {
        Cliente cliente = new Cliente();
        cliente.setId(10L);
        cliente.setNome("Cliente de teste");
        cliente.setTelefone("11999999999");
        when(clienteService.listarTodos()).thenReturn(List.of(cliente));

        mockMvc.perform(get("/api/clientes")
                        .header("Authorization", "Bearer token-admin"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].nome").value("Cliente de teste"))
                .andExpect(jsonPath("$[0].telefone").doesNotExist())
                .andExpect(jsonPath("$[0].id").doesNotExist());
    }
}
