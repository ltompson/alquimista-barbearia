package com.barbearia.agendamentos.config;

import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.mock.web.MockFilterChain;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneId;
import java.time.ZoneOffset;
import static org.junit.jupiter.api.Assertions.*;

class LimiteRequisicoesPublicasTest {
    private static class Relogio extends Clock {
        long millis = 100_000;
        public ZoneId getZone() { return ZoneOffset.UTC; }
        public Clock withZone(ZoneId zone) { return this; }
        public Instant instant() { return Instant.ofEpochMilli(millis); }
    }

    private MockHttpServletResponse chamar(LimiteRequisicoesPublicas f, String metodo, String path) throws Exception {
        var req = new MockHttpServletRequest(metodo, path);
        req.setServletPath(path);
        var res = new MockHttpServletResponse();
        var chain = new MockFilterChain();
        f.doFilter(req, res, chain);
        if (res.getStatus() == 429) {
            assertNull(chain.getRequest());
            assertNotNull(res.getHeader("Retry-After"));
            assertTrue(res.getContentAsString().contains("Muitas"));
        } else assertNotNull(chain.getRequest());
        return res;
    }

    @Test void limitaReservasEReabreAposJanela() throws Exception {
        var r = new Relogio();
        var f = new LimiteRequisicoesPublicas(r);
        for(int i=0;i<15;i++) assertEquals(200,chamar(f,"POST","/api/agendamentos").getStatus());
        var bloqueio=chamar(f,"POST","/api/agendamentos");
        assertEquals(429,bloqueio.getStatus());
        assertEquals("60",bloqueio.getHeader("Retry-After"));
        r.millis+=59_999;
        assertEquals(429,chamar(f,"POST","/api/agendamentos").getStatus());
        r.millis++;
        assertEquals(200,chamar(f,"POST","/api/agendamentos").getStatus());
    }

    @Test void limitesIndependentesSemBloquearConsultasEOperacoesInternas() throws Exception {
        var f=new LimiteRequisicoesPublicas(new Relogio());
        for(int i=0;i<30;i++) assertEquals(200,chamar(f,"POST","/api/auth/login").getStatus());
        assertEquals(429,chamar(f,"POST","/api/auth/login").getStatus());
        for(int i=0;i<10;i++) assertEquals(200,chamar(f,"POST","/api/auth/recuperar-senha").getStatus());
        assertEquals(429,chamar(f,"POST","/api/auth/recuperar-senha").getStatus());
        assertEquals(200,chamar(f,"POST","/api/agendamentos").getStatus());
        assertEquals(200,chamar(f,"GET","/api/agendamentos").getStatus());
        assertEquals(200,chamar(f,"OPTIONS","/api/auth/login").getStatus());
        assertEquals(200,chamar(f,"POST","/api/agendamentos/1/reagendar").getStatus());
    }
}
