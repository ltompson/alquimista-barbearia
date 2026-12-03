package com.barbearia.agendamentos.service;

import java.net.URI;
import java.net.http.*;
import java.nio.charset.StandardCharsets;
import java.security.*;
import java.security.spec.PKCS8EncodedKeySpec;
import java.time.*;
import java.util.*;
import org.springframework.stereotype.Component;
import org.springframework.core.env.Environment;

/** RFC 8030/8291/8292: payload criptografado por inscrição. */
@Component
public class WebPushSender {
    private final String publicKey, privateKey;
    private volatile HttpClient client;
    public WebPushSender(Environment env) {
        publicKey = env.getProperty("PUSH_PUBLIC_KEY", "").trim();
        privateKey = env.getProperty("PUSH_PRIVATE_KEY", "").trim();
    }
    public boolean enabled() {
        try {
            byte[] key = Base64.getUrlDecoder().decode(publicKey);
            return key.length == 65 && key[0] == 4 && !privateKey.isEmpty();
        } catch (IllegalArgumentException e) { return false; }
    }
    public String publicKey() { return publicKey; }
    static URI validatedEndpoint(String endpoint) {
        if (endpoint == null || endpoint.length() > 2000) throw new IllegalArgumentException("Endpoint inválido.");
        URI uri;
        try { uri = URI.create(endpoint); }
        catch (IllegalArgumentException e) { throw new IllegalArgumentException("Endpoint inválido."); }
        String host = uri.getHost() == null ? "" : uri.getHost().toLowerCase(Locale.ROOT);
        boolean known = host.equals("fcm.googleapis.com")
                || host.equals("updates.push.services.mozilla.com")
                || host.equals("web.push.apple.com") || host.endsWith(".push.apple.com")
                || host.endsWith(".notify.windows.com");
        if (!"https".equals(uri.getScheme()) || !known || uri.getUserInfo() != null
                || uri.getFragment() != null || (uri.getPort() != -1 && uri.getPort() != 443)
                || uri.getPath() == null || uri.getPath().length() < 2)
            throw new IllegalArgumentException("Serviço de push não suportado.");
        return uri;
    }
    static String token(String aud, String encodedPrivateKey, long expires) throws Exception {
        var key = KeyFactory.getInstance("EC").generatePrivate(
                new PKCS8EncodedKeySpec(Base64.getUrlDecoder().decode(encodedPrivateKey)));
        var b64 = Base64.getUrlEncoder().withoutPadding();
        String header = b64.encodeToString("{\"typ\":\"JWT\",\"alg\":\"ES256\"}".getBytes(StandardCharsets.UTF_8));
        String claims = b64.encodeToString(("{\"aud\":\"" + aud + "\",\"exp\":" + expires + ",\"sub\":\"https://alquimista-barbearia.onrender.com\"}").getBytes(StandardCharsets.UTF_8));
        String input = header + "." + claims;
        Signature sig = Signature.getInstance("SHA256withECDSAinP1363Format");
        sig.initSign(key);
        sig.update(input.getBytes(StandardCharsets.US_ASCII));
        return input + "." + b64.encodeToString(sig.sign());
    }
    public int send(String endpoint, String p256dh, String auth, String message) throws Exception {
        URI uri = validatedEndpoint(endpoint);
        String jwt = token("https://" + uri.getHost(), privateKey, Instant.now().plusSeconds(3600).getEpochSecond());
        byte[] payload = p256dh != null && auth != null && message != null ? WebPushEncryption.encrypt(p256dh, auth, message) : null;
        var builder = HttpRequest.newBuilder(uri).timeout(Duration.ofSeconds(5))
                .header("Authorization", "vapid t=" + jwt + ", k=" + publicKey)
                .header("TTL", "3600").header("Urgency", "high");
        if (payload != null) builder.header("Content-Encoding","aes128gcm").header("Content-Type","application/octet-stream");
        HttpRequest req = builder.POST(payload == null ? HttpRequest.BodyPublishers.noBody() : HttpRequest.BodyPublishers.ofByteArray(payload)).build();
        if (client == null) {
            synchronized(this) {
                if (client == null) client = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(3))
                    .followRedirects(HttpClient.Redirect.NEVER).build();
            }
        }
        return client.send(req, HttpResponse.BodyHandlers.discarding()).statusCode();
    }
}
