package com.barbearia.agendamentos.config;

import com.barbearia.agendamentos.controller.FidelidadeController;
import com.barbearia.agendamentos.dto.CartaoFidelidadeDTO;
import com.barbearia.agendamentos.repository.AdminRepository;
import com.barbearia.agendamentos.service.AgendamentoService;
import com.barbearia.agendamentos.service.FidelidadeService;
import com.barbearia.agendamentos.service.JwtService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import java.util.List;

import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@WebMvcTest(controllers = FidelidadeController.class)
@Import({SecurityConfig.class, JwtFilter.class})
class FidelidadeAcessoTest {
    @Autowired MockMvc mvc;
    @MockitoBean JwtService jwtService;
    @MockitoBean AdminRepository adminRepository;
    @MockitoBean AgendamentoService agenda;
    @MockitoBean FidelidadeService fidelidade;

    @Test void anonimoNaoPodeConfirmarConsultarPorIdOuGerarLink() throws Exception {
        mvc.perform(patch("/api/fidelidade/atendimentos/1").contentType(MediaType.APPLICATION_JSON)
                .content("{\"decisao\":\"REALIZADO\",\"resgate\":false}"))
                .andExpect(status().is4xxClientError());
        mvc.perform(patch("/api/fidelidade/atendimentos/1/correcao").contentType(MediaType.APPLICATION_JSON)
                .content("{}")).andExpect(status().is4xxClientError());
        mvc.perform(get("/api/fidelidade/atendimentos/1/cartao"))
                .andExpect(status().is4xxClientError());
        mvc.perform(post("/api/fidelidade/atendimentos/1/compartilhar"))
                .andExpect(status().is4xxClientError());
        verifyNoInteractions(agenda, fidelidade);
    }

    @Test void consultaPublicaUsaTokenNoCorpoSemCache() throws Exception {
        String token = "a".repeat(43);
        when(fidelidade.consultar(token,null)).thenReturn(new CartaoFidelidadeDTO(0,0,0,10,List.of()));
        mvc.perform(post("/api/fidelidade/cartao").contentType(MediaType.APPLICATION_JSON)
                .content("{\"token\":\"" + token + "\"}"))
                .andExpect(status().isOk()).andExpect(header().string("Cache-Control","no-store"))
                .andExpect(jsonPath("$.carimbos").value(0))
                .andExpect(jsonPath("$.telefone").doesNotExist());
        verify(fidelidade).consultar(token,null);
    }
}
