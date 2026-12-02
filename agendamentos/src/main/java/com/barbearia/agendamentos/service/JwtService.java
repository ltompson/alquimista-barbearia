
package com.barbearia.agendamentos.service;

import io.jsonwebtoken.Claims;
import io.jsonwebtoken.JwtException;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.SignatureAlgorithm;
import io.jsonwebtoken.security.Keys;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import java.nio.charset.StandardCharsets;
import java.security.Key;
import java.util.Date;
import java.util.HashMap;
import java.util.Locale;
import java.util.Map;

@Service
public class JwtService {

    @Value("${jwt.secret}")
    private String secret;

    @Value("${jwt.expiration}")
    private long expiration;

    private Key getKey() {

        if (secret == null || secret.isBlank()) {
            throw new IllegalStateException(
                    "JWT secret nao configurado."
            );
        }

        if (secret.getBytes(StandardCharsets.UTF_8).length < 32) {
            throw new IllegalStateException(
                    "A chave JWT HS256 deve possuir pelo menos 32 bytes."
            );
        }

        if (expiration <= 0) {
            throw new IllegalStateException(
                    "JWT expiration invalido."
            );
        }

        return Keys.hmacShaKeyFor(
                secret.getBytes(StandardCharsets.UTF_8)
        );
    }

    public String gerarToken(
            String usuario,
            String role,
            Long barbeiroId
    ) {

        if (usuario == null || usuario.isBlank()) {
            throw new IllegalArgumentException(
                    "Usuario obrigatorio para gerar o token."
            );
        }

        if (role == null || role.isBlank()) {
            throw new IllegalArgumentException(
                    "Perfil obrigatorio para gerar o token."
            );
        }

        String roleNormalizada =
                role.trim().toUpperCase(Locale.ROOT);

        if (!roleNormalizada.equals("ADMIN")
                && !roleNormalizada.equals("FUNCIONARIO")) {
            throw new IllegalArgumentException(
                    "Perfil invalido para gerar o token."
            );
        }

        if ("FUNCIONARIO".equals(roleNormalizada)
                && barbeiroId == null) {
            throw new IllegalArgumentException(
                    "Funcionario deve possuir barbeiro associado."
            );
        }

        if (barbeiroId != null && barbeiroId <= 0) {
            throw new IllegalArgumentException(
                    "Identificador do barbeiro invalido."
            );
        }

        Map<String, Object> claims = new HashMap<>();

        claims.put("role", roleNormalizada);

        if (barbeiroId != null) {
            claims.put("barbeiroId", barbeiroId);
        }

        Date agora = new Date();

        return Jwts.builder()
                .setSubject(usuario.trim())
                .addClaims(claims)
                .setIssuedAt(agora)
                .setExpiration(
                        new Date(agora.getTime() + expiration)
                )
                .signWith(getKey(), SignatureAlgorithm.HS256)
                .compact();
    }

    public String extrairUsuario(String token) {
        return getClaims(token).getSubject();
    }

    public String extrairRole(String token) {
        return getClaims(token).get("role", String.class);
    }

    public Long extrairBarbeiroId(String token) {

        Object valor = getClaims(token).get("barbeiroId");

        if (valor == null) {
            return null;
        }

        if (!(valor instanceof Number numero)) {
            throw new JwtException(
                    "Identificador do barbeiro invalido no token."
            );
        }

        return numero.longValue();
    }

    private Claims getClaims(String token) {

        if (token == null || token.isBlank()) {
            throw new IllegalArgumentException(
                    "Token JWT nao informado."
            );
        }

        return Jwts.parserBuilder()
                .setSigningKey(getKey())
                .build()
                .parseClaimsJws(token)
                .getBody();
    }

    public boolean validarToken(String token) {

        try {
            Claims claims = getClaims(token);

            return claims.getSubject() != null
                    && !claims.getSubject().isBlank()
                    && claims.getExpiration() != null
                    && claims.getExpiration().after(new Date());

        } catch (JwtException | IllegalArgumentException e) {
            return false;
        }
    }
}
