package com.barbearia.agendamentos.service;

import com.barbearia.agendamentos.dto.CartaoFidelidadeDTO;
import com.barbearia.agendamentos.entity.Cliente;
import com.barbearia.agendamentos.exception.RecursoNaoEncontradoException;
import com.barbearia.agendamentos.repository.AgendamentoRepository;
import com.barbearia.agendamentos.repository.ClienteRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.Base64;
import java.util.HexFormat;

@Service
@RequiredArgsConstructor
public class FidelidadeService {
    private final AgendamentoService agenda;
    private final AgendamentoRepository agendamentos;
    private final ClienteRepository clientes;
    private static final SecureRandom RANDOM = new SecureRandom();

    public record Compartilhamento(String token, CartaoFidelidadeDTO cartao) {}

    private Cliente clientePermitido(Long reserva, String usuario) {
        var a = agenda.buscarPorId(reserva);
        agenda.validarAcessoAoBarbeiro(usuario, a.getBarbeiro().getId());
        return a.getCliente();
    }

    @Transactional(readOnly = true)
    public CartaoFidelidadeDTO cartaoInterno(Long reserva, String usuario) {
        return cartao(clientePermitido(reserva, usuario));
    }

    @Transactional
    public Compartilhamento compartilhar(Long reserva, String usuario) {
        Cliente cliente = clientePermitido(reserva, usuario);
        cliente = clientes.findByIdParaFidelidade(cliente.getId())
                .orElseThrow(FidelidadeService::indisponivel);
        byte[] bytes = new byte[32];
        RANDOM.nextBytes(bytes);
        String token = Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
        cliente.setFidelidadeTokenHash(hash(token));
        cliente.setFidelidadeTokenExpiraEm(agora().plusDays(90));
        clientes.save(cliente);
        return new Compartilhamento(token, cartao(cliente));
    }

    @Transactional(readOnly = true)
    public CartaoFidelidadeDTO consultar(String token, String telefoneReserva) {
        if (token == null || !token.matches("[A-Za-z0-9_-]{43}")) throw indisponivel();
        Cliente cliente = clientes.findByFidelidadeTokenHash(hash(token)).orElseThrow(FidelidadeService::indisponivel);
        if (cliente.getFidelidadeTokenExpiraEm() == null || !cliente.getFidelidadeTokenExpiraEm().isAfter(agora())) {
            throw indisponivel();
        }
        // Ao exibir após nova reserva no mesmo dispositivo, o telefone tem de corresponder.
        if (telefoneReserva != null && !normalizar(telefoneReserva).equals(normalizar(cliente.getTelefone()))) {
            throw indisponivel();
        }
        return cartao(cliente);
    }

    private CartaoFidelidadeDTO cartao(Cliente c) {
        return CartaoFidelidadeDTO.de(agendamentos.findByClienteId(c.getId()));
    }

    private static LocalDateTime agora() { return LocalDateTime.now(ZoneId.of("America/Fortaleza")); }

    private static String normalizar(String telefone) {
        String n = telefone.replaceAll("\\D", "");
        if ((n.length() == 12 || n.length() == 13) && n.startsWith("55")) return n.substring(2);
        return n;
    }

    private static String hash(String token) {
        try {
            return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256")
                    .digest(token.getBytes(StandardCharsets.UTF_8)));
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException("SHA-256 indisponível", e);
        }
    }

    private static RecursoNaoEncontradoException indisponivel() {
        return new RecursoNaoEncontradoException("Cartão indisponível. Solicite um novo link à barbearia.");
    }
}
