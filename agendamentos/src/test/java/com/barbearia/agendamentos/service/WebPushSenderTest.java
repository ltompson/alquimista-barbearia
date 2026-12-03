package com.barbearia.agendamentos.service;

import org.junit.jupiter.api.Test;
import java.security.*;
import java.security.spec.ECGenParameterSpec;
import java.nio.charset.StandardCharsets;
import java.util.Base64;
import static org.junit.jupiter.api.Assertions.*;

class WebPushSenderTest {
    @Test void aceitaProvedoresConhecidos() {
        assertNotNull(WebPushSender.validatedEndpoint("https://fcm.googleapis.com/fcm/send/abc"));
        assertNotNull(WebPushSender.validatedEndpoint("https://updates.push.services.mozilla.com/wpush/v2/abc"));
        assertNotNull(WebPushSender.validatedEndpoint("https://web.push.apple.com/abc"));
    }
    @Test void rejeitaDestinosArbitrarios() {
        for (String s : new String[]{"http://fcm.googleapis.com/fcm/send/abc","https://localhost/a",
                "https://169.254.169.254/a","https://fcm.googleapis.com.example.org/a",
                "https://user@fcm.googleapis.com/a","https://fcm.googleapis.com:444/a",
                "https://fcm.googleapis.com/a#x","https://fcm.googleapis.com/","not-a-url"}) {
            assertThrows(IllegalArgumentException.class, () -> WebPushSender.validatedEndpoint(s));
        }
    }
    @Test void assinaturaVapidValidaNoFormatoJose() throws Exception {
        var gen=KeyPairGenerator.getInstance("EC");
        gen.initialize(new ECGenParameterSpec("secp256r1"));
        var pair=gen.generateKeyPair();
        var key=Base64.getUrlEncoder().withoutPadding().encodeToString(pair.getPrivate().getEncoded());
        String jwt=WebPushSender.token("https://fcm.googleapis.com",key,1234567890L);
        var parts=jwt.split("\\.");
        assertEquals(3,parts.length);
        byte[] signature=Base64.getUrlDecoder().decode(parts[2]);
        assertEquals(64,signature.length);
        var verifier=Signature.getInstance("SHA256withECDSAinP1363Format");
        verifier.initVerify(pair.getPublic());
        verifier.update((parts[0]+"."+parts[1]).getBytes(StandardCharsets.US_ASCII));
        assertTrue(verifier.verify(signature));
        String payload=new String(Base64.getUrlDecoder().decode(parts[1]),StandardCharsets.UTF_8);
        assertEquals("{\"aud\":\"https://fcm.googleapis.com\",\"exp\":1234567890,\"sub\":\"https://alquimista-barbearia.onrender.com\"}",payload);
    }
}
