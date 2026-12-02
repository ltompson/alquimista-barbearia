
package com.barbearia.agendamentos.service;

import com.barbearia.agendamentos.dto.BarbeiroAtualizacaoDTO;
import com.barbearia.agendamentos.dto.BarbeiroCadastroDTO;
import com.barbearia.agendamentos.entity.Admin;
import com.barbearia.agendamentos.entity.Barbeiro;
import com.barbearia.agendamentos.exception.RecursoNaoEncontradoException;
import com.barbearia.agendamentos.repository.BarbeiroRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Locale;

@Service
@RequiredArgsConstructor
public class BarbeiroService {

    private static final int TAMANHO_MAXIMO_NOME = 100;
    private static final int TAMANHO_MAXIMO_TELEFONE = 20;

    private final BarbeiroRepository barbeiroRepository;
    private final AdminService adminService;

    @Transactional(readOnly = true)
    public List<Barbeiro> listarAtivos() {
        return barbeiroRepository.findAll()
                .stream()
                .filter(barbeiro -> Boolean.TRUE.equals(barbeiro.getAtivo()))
                .toList();
    }

    @Transactional(readOnly = true)
    public List<Barbeiro> listarTodos() {
        return barbeiroRepository.findAll();
    }

    @Transactional(readOnly = true)
    public Barbeiro buscarPorId(Long id) {
        validarId(id);

        return barbeiroRepository.findById(id)
                .orElseThrow(() ->
                        new RecursoNaoEncontradoException("Barbeiro não encontrado."));
    }

    @Transactional(readOnly = true)
    public Barbeiro buscarPorIdPermitido(Long id, String usuario) {
        validarId(id);

        if (usuario == null || usuario.isBlank()) {
            throw new AccessDeniedException("Usuário não autenticado.");
        }

        Admin admin = adminService.buscarPorUsuario(usuario);

        if (!Boolean.TRUE.equals(admin.getAtivo())) {
            throw new AccessDeniedException("Conta inativa.");
        }

        String role = admin.getRole() == null
                ? ""
                : admin.getRole().trim().toUpperCase(Locale.ROOT);

        if ("ADMIN".equals(role)) {
            return buscarPorId(id);
        }

        if (!"FUNCIONARIO".equals(role)
                || admin.getBarbeiroId() == null
                || !admin.getBarbeiroId().equals(id)) {
            throw new AccessDeniedException(
                    "Você não pode consultar os dados deste barbeiro."
            );
        }

        return buscarPorId(id);
    }

    /*
     * Mantém o bloqueio pessimista utilizado pelo fluxo de agendamento.
     * A transação deve ser controlada pelo serviço que realiza a operação.
     */
    public Barbeiro buscarPorIdParaAgendamento(Long id) {
        validarId(id);

        return barbeiroRepository.findByIdForUpdate(id)
                .orElseThrow(() ->
                        new RecursoNaoEncontradoException("Barbeiro não encontrado."));
    }

    @Transactional
    public Barbeiro salvar(BarbeiroCadastroDTO dados) {
        validarDadosObrigatorios(
                dados == null ? null : dados.nome(),
                dados == null ? null : dados.telefone(),
                dados == null ? null : dados.ativo()
        );

        Barbeiro barbeiro = new Barbeiro();

        barbeiro.setNome(normalizarNome(dados.nome()));
        barbeiro.setTelefone(normalizarTelefone(dados.telefone()));
        barbeiro.setAtivo(dados.ativo());

        return barbeiroRepository.save(barbeiro);
    }

    @Transactional
    public Barbeiro atualizar(Long id, BarbeiroAtualizacaoDTO dados) {
        validarId(id);

        validarDadosObrigatorios(
                dados == null ? null : dados.nome(),
                dados == null ? null : dados.telefone(),
                dados == null ? null : dados.ativo()
        );

        Barbeiro existente = buscarPorId(id);

        existente.setNome(normalizarNome(dados.nome()));
        existente.setTelefone(normalizarTelefone(dados.telefone()));
        existente.setAtivo(dados.ativo());

        return barbeiroRepository.save(existente);
    }

    @Transactional
    public Barbeiro toggleAtivo(Long id) {
        Barbeiro barbeiro = buscarPorId(id);

        barbeiro.setAtivo(!Boolean.TRUE.equals(barbeiro.getAtivo()));

        return barbeiroRepository.save(barbeiro);
    }

    /*
     * Exclusão lógica: preserva agendamentos, disponibilidades,
     * bloqueios e histórico do barbeiro.
     *
     * A operação é idempotente: um barbeiro já inativo permanece inativo.
     */
    @Transactional
    public void deletar(Long id) {
        Barbeiro barbeiro = buscarPorId(id);

        if (Boolean.TRUE.equals(barbeiro.getAtivo())) {
            barbeiro.setAtivo(false);
            barbeiroRepository.save(barbeiro);
        }
    }

    private void validarId(Long id) {
        if (id == null || id <= 0) {
            throw new IllegalArgumentException(
                    "O ID do barbeiro deve ser válido."
            );
        }
    }

    private void validarDadosObrigatorios(
            String nome,
            String telefone,
            Boolean ativo
    ) {
        validarTexto(
                nome,
                TAMANHO_MAXIMO_NOME,
                "O nome do barbeiro"
        );

        validarTexto(
                telefone,
                TAMANHO_MAXIMO_TELEFONE,
                "O telefone do barbeiro"
        );

        if (ativo == null) {
            throw new IllegalArgumentException(
                    "O estado ativo do barbeiro deve ser informado."
            );
        }
    }

    private void validarTexto(String valor, int tamanhoMaximo, String campo) {
        if (valor == null || valor.isBlank()) {
            throw new IllegalArgumentException(campo + " é obrigatório.");
        }

        if (valor.trim().length() > tamanhoMaximo) {
            throw new IllegalArgumentException(
                    campo + " deve possuir no máximo "
                            + tamanhoMaximo + " caracteres."
            );
        }
    }

    private String normalizarNome(String nome) {
        return nome.trim();
    }

    private String normalizarTelefone(String telefone) {
        return telefone.trim();
    }
}
