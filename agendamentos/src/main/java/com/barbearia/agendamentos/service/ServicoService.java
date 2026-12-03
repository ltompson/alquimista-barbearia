
package com.barbearia.agendamentos.service;

import com.barbearia.agendamentos.entity.Servico;
import com.barbearia.agendamentos.repository.ServicoRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.List;

@Service
@RequiredArgsConstructor
@Transactional
public class ServicoService {

    private final ServicoRepository servicoRepository;

    // Lista somente serviços ativos para a tela pública.
    @Transactional(readOnly = true)
    public List<Servico> listarAtivos() {
        return servicoRepository.findAll()
                .stream()
                .filter(servico -> Boolean.TRUE.equals(servico.getAtivo()))
                .toList();
    }

    // Lista todos os serviços para o painel administrativo.
    @Transactional(readOnly = true)
    public List<Servico> listarTodos() {
        return servicoRepository.findAll();
    }

    // Busca um serviço pelo identificador.
    @Transactional(readOnly = true)
    public Servico buscarPorId(Long id) {

        if (id == null || id <= 0) {
            throw new IllegalArgumentException(
                    "Identificador do servico invalido."
            );
        }

        return servicoRepository.findById(id)
                .orElseThrow(() -> new IllegalArgumentException(
                        "Servico nao encontrado."
                ));
    }

    // Cadastra um novo serviço.
    public Servico salvar(Servico servico) {

        validarDados(servico);

        servico.setNome(servico.getNome().trim());

        if (servico.getAtivo() == null) {
            servico.setAtivo(true);
        }

        return servicoRepository.save(servico);
    }

    // Atualiza os dados de um serviço existente.
    public Servico atualizar(Long id, Servico servico) {

        if (servico == null) {
            throw new IllegalArgumentException(
                    "Os dados do servico sao obrigatorios."
            );
        }

        Servico existente = buscarPorId(id);

        validarDados(servico);

        existente.setNome(servico.getNome().trim());
        existente.setPreco(servico.getPreco());
        existente.setDuracaoMinutos(servico.getDuracaoMinutos());

        // Preserva o status atual caso ele não seja informado.
        if (servico.getAtivo() != null) {
            existente.setAtivo(servico.getAtivo());
        }

        return servicoRepository.save(existente);
    }

    // Ativa ou desativa um serviço.
    public Servico toggleAtivo(Long id) {

        Servico servico = buscarPorId(id);

        servico.setAtivo(!Boolean.TRUE.equals(servico.getAtivo()));

        return servicoRepository.save(servico);
    }

    // Exclui um serviço existente.
    public void deletar(Long id) {

        Servico servico = buscarPorId(id);

        servicoRepository.delete(servico);
    }

    // Valida os dados obrigatórios do serviço.
    private void validarDados(Servico servico) {

        if (servico == null) {
            throw new IllegalArgumentException(
                    "Os dados do servico sao obrigatorios."
            );
        }

        if (servico.getNome() == null
                || servico.getNome().isBlank()) {
            throw new IllegalArgumentException(
                    "O nome do servico e obrigatorio."
            );
        }

        if (servico.getNome().trim().length() > 100) {
            throw new IllegalArgumentException(
                    "O nome do servico deve possuir no maximo 100 caracteres."
            );
        }

        if (servico.getPreco() == null
                || servico.getPreco().compareTo(BigDecimal.ZERO) <= 0) {
            throw new IllegalArgumentException(
                    "O preco deve ser maior que zero."
            );
        }

        if (servico.getPreco().scale() > 2
                || servico.getPreco().precision() > 8) {
            throw new IllegalArgumentException(
                    "O preco deve respeitar o limite de 8 digitos e 2 casas decimais."
            );
        }

        if (servico.getDuracaoMinutos() == null
                || servico.getDuracaoMinutos() <= 0 || servico.getDuracaoMinutos() > 660) {
            throw new IllegalArgumentException(
                    "A duracao deve estar entre 1 e 660 minutos."
            );
        }

    }
}
