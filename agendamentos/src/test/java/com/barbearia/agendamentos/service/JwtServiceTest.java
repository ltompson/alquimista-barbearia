
package com.barbearia.agendamentos.service;

import io.jsonwebtoken.ExpiredJwtException;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.SignatureAlgorithm;
import io.jsonwebtoken.security.Keys;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.lang.reflect.Field;
import java.nio.charset.StandardCharsets;
import java.security.Key;
import java.util.Date;

import static org.junit.jupiter.api.Assertions.*;

class JwtServiceTest {

    private static final String SECRET =
            "chave-secreta-de-teste-com-mais-de-32-bytes-para-hs256";

    private static final String OTHER_SECRET =
            "outra-chave-secreta-de-teste-com-mais-de-32-bytes-hs256";

    private static final long EXPIRATION = 3_600_000L;

    private JwtService jwtService;

    @BeforeEach
    void configurar() throws Exception {
        jwtService = new JwtService();

        definirCampo("secret", SECRET);
        definirCampo("expiration", EXPIRATION);
    }

    private void definirCampo(String nome, Object valor)
            throws Exception {

        Field campo = JwtService.class.getDeclaredField(nome);
        campo.setAccessible(true);
        campo.set(jwtService, valor);
    }

    private String gerarTokenExpirado() {
        Date agora = new Date();

        return Jwts.builder()
                .setSubject("usuario.teste")
                .claim("role", "ADMIN")
                .setIssuedAt(new Date(agora.getTime() - 10_000))
                .setExpiration(new Date(agora.getTime() - 1_000))
                .signWith(
                        Keys.hmacShaKeyFor(
                                SECRET.getBytes(StandardCharsets.UTF_8)
                        ),
                        SignatureAlgorithm.HS256
                )
                .compact();
    }

    private String gerarTokenComOutraAssinatura() {
        Date agora = new Date();

        Key chave = Keys.hmacShaKeyFor(
                OTHER_SECRET.getBytes(StandardCharsets.UTF_8)
        );

        return Jwts.builder()
                .setSubject("usuario.teste")
                .claim("role", "ADMIN")
                .setIssuedAt(agora)
                .setExpiration(new Date(agora.getTime() + EXPIRATION))
                .signWith(chave, SignatureAlgorithm.HS256)
                .compact();
    }

    @Test
    void rejeitaVinculoAposTrocaDeSenha() {
        String token = jwtService.gerarToken("admin.teste", "ADMIN", null, "hash-anterior");
        assertTrue(jwtService.validarVinculoSenha(token, "hash-anterior"));
        assertFalse(jwtService.validarVinculoSenha(token, "hash-novo"));
        assertFalse(jwtService.validarVinculoSenha(gerarTokenComOutraAssinaturaComChaveAtualSemVinculo(), "hash-anterior"));
    }

    private String gerarTokenComOutraAssinaturaComChaveAtualSemVinculo() {
        Date agora = new Date();
        return Jwts.builder().setSubject("admin.teste").claim("role", "ADMIN")
                .setExpiration(new Date(agora.getTime() + EXPIRATION))
                .signWith(Keys.hmacShaKeyFor(SECRET.getBytes(StandardCharsets.UTF_8)), SignatureAlgorithm.HS256)
                .compact();
    }

    @Test
    void deveGerarTokenValidoParaAdminSemBarbeiro() {
        String token = jwtService.gerarToken(
                "admin.teste",
                "ADMIN",
                null, "hash-teste"
        );

        assertNotNull(token);
        assertFalse(token.isBlank());
        assertTrue(jwtService.validarToken(token));

        assertEquals("admin.teste", jwtService.extrairUsuario(token));
        assertEquals("ADMIN", jwtService.extrairRole(token));
        assertNull(jwtService.extrairBarbeiroId(token));
    }

    @Test
    void deveGerarTokenValidoParaFuncionarioComBarbeiro() {
        String token = jwtService.gerarToken(
                "funcionario.teste",
                "FUNCIONARIO",
                10L, "hash-teste"
        );

        assertTrue(jwtService.validarToken(token));
        assertEquals(
                "funcionario.teste",
                jwtService.extrairUsuario(token)
        );
        assertEquals("FUNCIONARIO", jwtService.extrairRole(token));
        assertEquals(10L, jwtService.extrairBarbeiroId(token));
    }

    @Test
    void deveNormalizarUsuarioEPerfilAoGerarToken() {
        String token = jwtService.gerarToken(
                "  usuario.teste  ",
                "  funcionario  ",
                5L, "hash-teste"
        );

        assertEquals("usuario.teste", jwtService.extrairUsuario(token));
        assertEquals("FUNCIONARIO", jwtService.extrairRole(token));
    }

    @Test
    void deveRejeitarUsuarioNulo() {
        assertThrows(
                IllegalArgumentException.class,
                () -> jwtService.gerarToken(null, "ADMIN", null, "hash-teste")
        );
    }

    @Test
    void deveRejeitarUsuarioEmBranco() {
        assertThrows(
                IllegalArgumentException.class,
                () -> jwtService.gerarToken("   ", "ADMIN", null, "hash-teste")
        );
    }

    @Test
    void deveRejeitarPerfilNulo() {
        assertThrows(
                IllegalArgumentException.class,
                () -> jwtService.gerarToken("usuario", null, null, "hash-teste")
        );
    }

    @Test
    void deveRejeitarPerfilInvalido() {
        assertThrows(
                IllegalArgumentException.class,
                () -> jwtService.gerarToken("usuario", "GERENTE", null, "hash-teste")
        );
    }

    @Test
    void deveRejeitarFuncionarioSemBarbeiro() {
        assertThrows(
                IllegalArgumentException.class,
                () -> jwtService.gerarToken(
                        "funcionario",
                        "FUNCIONARIO",
                        null, "hash-teste")
        );
    }

    @Test
    void deveRejeitarIdentificadorDeBarbeiroZero() {
        assertThrows(
                IllegalArgumentException.class,
                () -> jwtService.gerarToken("usuario", "ADMIN", 0L, "hash-teste")
        );
    }

    @Test
    void deveRejeitarIdentificadorDeBarbeiroNegativo() {
        assertThrows(
                IllegalArgumentException.class,
                () -> jwtService.gerarToken("usuario", "ADMIN", -1L, "hash-teste")
        );
    }

    @Test
    void deveValidarTokenComAssinaturaCorreta() {
        String token = jwtService.gerarToken(
                "usuario.teste",
                "ADMIN",
                null, "hash-teste"
        );

        assertTrue(jwtService.validarToken(token));
    }

    @Test
    void deveRejeitarTokenExpirado() {
        String token = gerarTokenExpirado();

        assertFalse(jwtService.validarToken(token));
    }

    @Test
    void deveLancarExcecaoAoExtrairDadosDeTokenExpirado() {
        String token = gerarTokenExpirado();

        assertThrows(
                ExpiredJwtException.class,
                () -> jwtService.extrairUsuario(token)
        );
    }

    @Test
    void deveRejeitarTokenComAssinaturaDeOutraChave() {
        String token = gerarTokenComOutraAssinatura();

        assertFalse(jwtService.validarToken(token));
    }

    @Test
    void deveRejeitarTokenMalformado() {
        assertFalse(jwtService.validarToken("token-invalido"));
    }

    @Test
    void deveRetornarFalseParaTokenNulo() {
        assertFalse(jwtService.validarToken(null));
    }

    @Test
    void deveRetornarFalseParaTokenEmBranco() {
        assertFalse(jwtService.validarToken("   "));
    }

    @Test
    void deveLancarExcecaoAoExtrairUsuarioDeTokenNulo() {
        assertThrows(
                IllegalArgumentException.class,
                () -> jwtService.extrairUsuario(null)
        );
    }

    @Test
    void deveRejeitarSecretNulo() throws Exception {
        definirCampo("secret", null);

        assertThrows(
                IllegalStateException.class,
                () -> jwtService.gerarToken("usuario", "ADMIN", null, "hash-teste")
        );
    }

    @Test
    void deveRejeitarSecretEmBranco() throws Exception {
        definirCampo("secret", "   ");

        assertThrows(
                IllegalStateException.class,
                () -> jwtService.gerarToken("usuario", "ADMIN", null, "hash-teste")
        );
    }

    @Test
    void deveRejeitarSecretComMenosDe32Bytes() throws Exception {
        definirCampo("secret", "chave-curta");

        assertThrows(
                IllegalStateException.class,
                () -> jwtService.gerarToken("usuario", "ADMIN", null, "hash-teste")
        );
    }

    @Test
    void deveRejeitarExpiracaoIgualAZero() throws Exception {
        definirCampo("expiration", 0L);

        assertThrows(
                IllegalStateException.class,
                () -> jwtService.gerarToken("usuario", "ADMIN", null, "hash-teste")
        );
    }

    @Test
    void deveRejeitarExpiracaoNegativa() throws Exception {
        definirCampo("expiration", -1000L);

        assertThrows(
                IllegalStateException.class,
                () -> jwtService.gerarToken("usuario", "ADMIN", null, "hash-teste")
        );
    }
}
