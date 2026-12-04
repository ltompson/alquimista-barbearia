package com.barbearia.agendamentos.service;

import java.security.*;
import java.security.spec.*;
import java.math.BigInteger;
import java.time.LocalDateTime;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class WebPushEncryptionTest {
    @Test void rfc8291Vector() throws Exception {
        var ua=WebPushEncryption.decode("BCVxsr7N_eNgVRqvHtD0zTZsEc6-VV-JvLexhqUzORcxaOzi6-AYWXvTBHm4bjyPjs7Vd8pZGH6SRpkNtoIAiw4");
        var as=WebPushEncryption.decode("BP4z9KsN6nGRTbVYI_c7VJSPQTBtkgcy27mlmlMoZIIgDll6e3vCYLocInmYWAmS6TlzAC8wEqKK6PBru3jl7A8");
        var key=KeyFactory.getInstance("EC").generatePrivate(new ECPrivateKeySpec(new BigInteger(1,WebPushEncryption.decode("yfWPiYE-n46HLnH0KqZOF1fJJU3MYrct3AELtAQ-oRw")),WebPushEncryption.params()));
        byte[] out=WebPushEncryption.encryptRecord(ua,WebPushEncryption.decode("BTBZMqHH6r4Tts7J_aSIgg"),WebPushEncryption.ascii("When I grow up, I want to be a watermelon"),key,as,WebPushEncryption.decode("DGv6ra1nlYgDCS1FRnbzlw"));
        assertArrayEquals(WebPushEncryption.decode("DGv6ra1nlYgDCS1FRnbzlwAAEABBBP4z9KsN6nGRTbVYI_c7VJSPQTBtkgcy27mlmlMoZIIgDll6e3vCYLocInmYWAmS6TlzAC8wEqKK6PBru3jl7A_yl95bQpu6cVPTpK4Mqgkf1CXztLVBSt2Ks3oZwbuwXPXLWyouBWLVWGNWQexSgSxsj_Qulcy4a-fN"),out);
    }
    @Test void rejeitaChavesInvalidas(){
        assertThrows(IllegalArgumentException.class,()->WebPushEncryption.validate(null,"abc"));
        assertThrows(IllegalArgumentException.class,()->WebPushEncryption.validate("A".repeat(87),"A".repeat(22)));
    }
    @Test void mensagemComHorarioEPrivacidade(){
        var e=new WebPushService.AgendaAlterada(1,1,"NOVO","Cliente fictício","Corte social","Profissional A",LocalDateTime.of(2026,12,4,10,0),45);
        var m=WebPushService.mensagem(e,false);
        assertEquals("Novo agendamento\nCorte social\n04/12/2026 · 10:00–10:45 (45 min)",m);
        assertFalse(m.contains("Profissional A"));
        assertFalse(WebPushService.mensagem(e,true).contains("Profissional A"));
        assertFalse(m.contains("Cliente fictício"));
        assertTrue(WebPushService.mensagem(e,true).contains("Cliente fictício"));
    }
}
