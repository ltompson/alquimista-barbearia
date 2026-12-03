package com.barbearia.agendamentos.service;

import com.barbearia.agendamentos.entity.Admin;
import com.barbearia.agendamentos.repository.AdminRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.util.Base64;
import java.util.HexFormat;

@Service
@RequiredArgsConstructor
public class ContaService {
    private final AdminRepository repository;
    private final PasswordEncoder encoder;
    private static final SecureRandom RANDOM = new SecureRandom();

    @Transactional
    public void alterarSenha(String usuario, String atual, String nova) {
        validarNovaSenha(nova);
        Admin conta = autenticarConta(usuario, atual);
        if (encoder.matches(nova, conta.getSenha())) {
            throw new IllegalArgumentException("Escolha uma senha diferente da atual.");
        }
        substituirSenha(conta, nova);
    }

    @Transactional
    public String gerarCodigo(String usuario, String atual) {
        Admin conta = autenticarConta(usuario, atual);
        byte[] bytes = new byte[32];
        RANDOM.nextBytes(bytes);
        String codigo = Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
        conta.setCodigoRecuperacaoHash(hashCodigo(codigo, conta.getSenha()));
        repository.save(conta);
        return codigo;
    }

    @Transactional
    public void recuperarSenha(String usuario, String codigo, String nova) {
        validarNovaSenha(nova);
        if (usuario == null || usuario.isBlank() || usuario.length() > 50
                || codigo == null || !codigo.matches("[A-Za-z0-9_-]{43}")) {
            throw codigoInvalido();
        }
        Admin conta = repository.buscarContaComLock(usuario.trim())
                .filter(a -> Boolean.TRUE.equals(a.getAtivo()))
                .orElseThrow(ContaService::codigoInvalido);
        String salvo = conta.getCodigoRecuperacaoHash();
        String calculado = hashCodigo(codigo, conta.getSenha());
        if (salvo == null || !MessageDigest.isEqual(
                salvo.getBytes(StandardCharsets.US_ASCII),
                calculado.getBytes(StandardCharsets.US_ASCII))) {
            throw codigoInvalido();
        }
        substituirSenha(conta, nova);
    }

    @Transactional
    public Admin criarAdministrador(String solicitante, String atual, String nome,
                                   String usuario, String senha) {
        Admin autor = autenticarConta(solicitante, atual);
        if (!"ADMIN".equals(autor.getRole())) {
            throw new AccessDeniedException("Acesso restrito.");
        }
        validarNovaSenha(senha);
        if (nome == null || nome.isBlank() || nome.trim().length() > 100
                || usuario == null || !usuario.trim().matches("[A-Za-z0-9._-]{3,50}")) {
            throw new IllegalArgumentException("Informe nome e usuário válido (3 a 50 caracteres: letras, números, ponto, hífen ou sublinhado).");
        }
        String login = usuario.trim();
        if (repository.findByUsuario(login).isPresent()) {
            throw new IllegalArgumentException("Usuário já cadastrado.");
        }
        Admin conta = new Admin();
        conta.setNome(nome.trim());
        conta.setUsuario(login);
        conta.setSenha(encoder.encode(senha));
        conta.setRole("ADMIN");
        conta.setAtivo(true);
        conta.setBarbeiroId(null);
        return repository.save(conta);
    }

    private Admin autenticarConta(String usuario, String senha) {
        if (usuario == null || !senhaAceitavel(senha)) {
            throw new IllegalArgumentException("Senha atual incorreta.");
        }
        Admin conta = repository.buscarContaComLock(usuario)
                .filter(a -> Boolean.TRUE.equals(a.getAtivo()))
                .orElseThrow(() -> new IllegalArgumentException("Senha atual incorreta."));
        if (!encoder.matches(senha, conta.getSenha())) {
            throw new IllegalArgumentException("Senha atual incorreta.");
        }
        return conta;
    }

    private static boolean senhaAceitavel(String senha) {
        return senha != null && !senha.isBlank() && senha.length() <= 72
                && senha.getBytes(StandardCharsets.UTF_8).length <= 72;
    }

    private static void validarNovaSenha(String senha) {
        if (!senhaAceitavel(senha) || senha.codePointCount(0, senha.length()) < 12) {
            throw new IllegalArgumentException("A nova senha deve ter pelo menos 12 caracteres e no máximo 72 bytes.");
        }
    }

    private void substituirSenha(Admin conta, String nova) {
        conta.setSenha(encoder.encode(nova));
        conta.setCodigoRecuperacaoHash(null);
        repository.save(conta);
    }

    private static String hashCodigo(String codigo, String hashSenha) {
        try {
            byte[] digest = MessageDigest.getInstance("SHA-256")
                    .digest((codigo + ":" + hashSenha).getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(digest);
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException("SHA-256 indisponível", e);
        }
    }

    private static IllegalArgumentException codigoInvalido() {
        return new IllegalArgumentException("Usuário ou código de recuperação inválido.");
    }
}
