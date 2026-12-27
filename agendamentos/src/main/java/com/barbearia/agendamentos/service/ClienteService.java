package com.barbearia.agendamentos.service;

import com.barbearia.agendamentos.entity.Cliente;
import com.barbearia.agendamentos.repository.ClienteRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.util.List;

@Service
@RequiredArgsConstructor
public class ClienteService {

    private final ClienteRepository clienteRepository;

    public List<Cliente> listarTodos() {
        return clienteRepository.findAll();
    }

    public Cliente buscarPorId(Long id) {
        if (id == null || id <= 0) {
            throw new IllegalArgumentException("ID do cliente inválido");
        }

        return clienteRepository.findById(id)
                .orElseThrow(() -> new RuntimeException("Cliente não encontrado"));
    }

    public Cliente bloquearParaFidelidade(Long id) {
        return clienteRepository.findByIdParaFidelidade(id)
                .orElseThrow(() -> new com.barbearia.agendamentos.exception.RecursoNaoEncontradoException("Cliente não encontrado."));
    }

    public Cliente salvar(Cliente cliente) {
        if (cliente == null) {
            throw new IllegalArgumentException("Cliente não informado");
        }

        validarNome(cliente.getNome());

        String telefone = normalizarTelefone(cliente.getTelefone());
        validarTelefone(telefone);

        cliente.setNome(cliente.getNome().trim());
        cliente.setTelefone(telefone);

        return clienteRepository.save(cliente);
    }

    public Cliente buscarOuCriarPorTelefone(String nome, String telefone) {

        validarNome(nome);

        String nomeNormalizado = nome.trim();
        String telefoneNormalizado = normalizarTelefone(telefone);

        validarTelefone(telefoneNormalizado);

        return clienteRepository.findByTelefone(telefoneNormalizado)
                .orElseGet(() -> {
                    Cliente novo = new Cliente();

                    novo.setNome(nomeNormalizado);
                    novo.setTelefone(telefoneNormalizado);

                    return clienteRepository.save(novo);
                });
    }

    private void validarNome(String nome) {
        if (nome == null || nome.isBlank()) {
            throw new IllegalArgumentException("Nome do cliente é obrigatório");
        }

        if (nome.trim().length() > 100) {
            throw new IllegalArgumentException(
                    "Nome do cliente deve possuir no máximo 100 caracteres"
            );
        }
    }

    private String normalizarTelefone(String telefone) {
        if (telefone == null || telefone.isBlank()) {
            throw new IllegalArgumentException("Telefone do cliente é obrigatório");
        }

        return telefone.replaceAll("\\D", "");
    }

    private void validarTelefone(String telefone) {
        if (telefone.length() < 10 || telefone.length() > 13) {
            throw new IllegalArgumentException(
                    "Telefone inválido. Informe um telefone brasileiro com DDD"
            );
        }

        if (telefone.length() == 13 && !telefone.startsWith("55")) {
            throw new IllegalArgumentException("Código de país inválido");
        }

        if (telefone.length() == 12 && !telefone.startsWith("55")) {
            throw new IllegalArgumentException("Código de país inválido");
        }
    }
}