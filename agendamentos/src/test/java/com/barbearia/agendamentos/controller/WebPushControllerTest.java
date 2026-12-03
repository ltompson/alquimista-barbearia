package com.barbearia.agendamentos.controller;

import com.barbearia.agendamentos.service.WebPushService;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class WebPushControllerTest {
    @Test void cadastroAntigoMantemNomeDesativado() throws Exception {
        var service=mock(WebPushService.class);
        var mvc=MockMvcBuilders.standaloneSetup(new WebPushController(service)).build();
        mvc.perform(post("/api/notificacoes/dispositivos")
            .principal(new UsernamePasswordAuthenticationToken("fixture",null))
            .contentType(MediaType.APPLICATION_JSON)
            .content("""
                {"endpoint":"https://fcm.googleapis.com/fcm/send/fixture","nome":"QA",
                 "novos":true,"cancelamentos":true,"reagendamentos":false}
                """)).andExpect(status().isNoContent());
        verify(service).cadastrar("fixture","https://fcm.googleapis.com/fcm/send/fixture","QA",true,true,false,null,null,false);
    }
    @Test void nomeExigeOptInExplicito() throws Exception {
        var service=mock(WebPushService.class);
        var mvc=MockMvcBuilders.standaloneSetup(new WebPushController(service)).build();
        mvc.perform(post("/api/notificacoes/dispositivos")
            .principal(new UsernamePasswordAuthenticationToken("fixture",null))
            .contentType(MediaType.APPLICATION_JSON)
            .content("""
                {"endpoint":"https://fcm.googleapis.com/fcm/send/fixture","nome":"QA",
                 "novos":true,"cancelamentos":true,"reagendamentos":false,
                 "p256dh":"fixture","auth":"fixture","exibirCliente":true}
                """)).andExpect(status().isNoContent());
        verify(service).cadastrar("fixture","https://fcm.googleapis.com/fcm/send/fixture","QA",true,true,false,"fixture","fixture",true);
    }
}
