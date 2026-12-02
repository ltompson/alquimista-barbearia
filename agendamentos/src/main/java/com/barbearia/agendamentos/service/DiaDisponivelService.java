
package com.barbearia.agendamentos.service;

import com.barbearia.agendamentos.entity.Admin;
import com.barbearia.agendamentos.entity.Barbeiro;
import com.barbearia.agendamentos.entity.DiaDisponivel;
import com.barbearia.agendamentos.exception.ConflitoNegocioException;
import com.barbearia.agendamentos.exception.RecursoNaoEncontradoException;
import com.barbearia.agendamentos.repository.BarbeiroRepository;
import com.barbearia.agendamentos.repository.DiaDisponivelRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;

@Service
@RequiredArgsConstructor
@Transactional
public class DiaDisponivelService {

    private static final LocalTime INICIO_EXPEDIENTE =
            LocalTime.of(8, 0);

    private static final LocalTime FIM_EXPEDIENTE =
            LocalTime.of(19, 0);

    private final DiaDisponivelRepository repository;
    private final BarbeiroRepository barbeiroRepository;
    private final BarbeiroService barbeiroService;
    private final AdminService adminService;

    public DiaDisponivel criar(DiaDisponivel dia, String usuario) {

        if (dia == null) {
            throw new IllegalArgumentException(
                    "Os dados da disponibilidade são obrigatórios."
            );
        }

        if (dia.getData() == null) {
            throw new IllegalArgumentException(
                    "A data é obrigatória."
            );
        }

        if (dia.getBarbeiroId() == null
                || dia.getBarbeiroId() <= 0) {
            throw new IllegalArgumentException(
                    "O barbeiro é obrigatório."
            );
        }

        if (dia.getData().isBefore(LocalDate.now())) {
            throw new IllegalArgumentException(
                    "Não é permitido cadastrar datas passadas."
            );
        }

        Admin admin = validarUsuario(usuario);
        validarAdmin(admin);

        Long barbeiroId = dia.getBarbeiroId();

        Barbeiro barbeiro = barbeiroService.buscarPorIdParaAgendamento(barbeiroId);

        if (!Boolean.TRUE.equals(barbeiro.getAtivo())) {
            throw new IllegalArgumentException(
                    "Não é permitido cadastrar disponibilidade para barbeiro inativo."
            );
        }

        LocalTime horario = dia.getHorario();

        // Horário nulo significa liberação do dia inteiro.
        if (horario == null) {

            boolean jaPossuiDisponibilidade =
                    repository.existsByDataAndBarbeiroId(
                            dia.getData(),
                            barbeiroId
                    );

            if (jaPossuiDisponibilidade) {
                throw new ConflitoNegocioException(
                        "Já existe disponibilidade cadastrada para este dia."
                );
            }

        } else {

            validarHorario(horario);

            if (dia.getData().isEqual(LocalDate.now())
                    && !horario.isAfter(LocalTime.now())) {
                throw new IllegalArgumentException(
                        "Não é permitido liberar horários que já passaram."
                );
            }

            boolean diaInteiroLiberado =
                    repository.existsByDataAndBarbeiroIdAndHorarioIsNull(
                            dia.getData(),
                            barbeiroId
                    );

            if (diaInteiroLiberado) {
                throw new ConflitoNegocioException(
                        "O dia inteiro já está liberado para este barbeiro."
                );
            }

            boolean horarioDuplicado =
                    repository.existsByDataAndHorarioAndBarbeiroId(
                            dia.getData(),
                            horario,
                            barbeiroId
                    );

            if (horarioDuplicado) {
                throw new ConflitoNegocioException(
                        "Este horário já está cadastrado."
                );
            }
        }

        return repository.save(dia);
    }

    @Transactional(readOnly = true)
    public List<DiaDisponivel> listarPorData(LocalDate data) {

        if (data == null) {
            throw new IllegalArgumentException(
                    "A data é obrigatória."
            );
        }

        return repository.findByData(data);
    }

    @Transactional(readOnly = true)
    public boolean isDisponivelParaBarbeiro(
            LocalDate data,
            Long barbeiroId
    ) {

        if (data == null || barbeiroId == null || barbeiroId <= 0) {
            return false;
        }

        if (data.isBefore(LocalDate.now())) return false;
        Barbeiro barbeiro = barbeiroService.buscarPorId(barbeiroId);
        if (!Boolean.TRUE.equals(barbeiro.getAtivo())) return false;
        return ExpedienteSemanal.possuiExpediente(data)
                || repository.existsByDataAndBarbeiroId(
                data,
                barbeiroId
        );
    }

    public void deletar(Long id, String usuario) {

        if (id == null || id <= 0) {
            throw new IllegalArgumentException(
                    "Identificador da disponibilidade inválido."
            );
        }

        Admin admin = validarUsuario(usuario);
        validarAdmin(admin);

        // Primeira leitura: identifica o barbeiro da disponibilidade.
        DiaDisponivel disponibilidadeInicial = repository.findById(id)
                .orElseThrow(() ->
                        new RecursoNaoEncontradoException(
                                "Disponibilidade não encontrada."
                        )
                );

        Long barbeiroId = disponibilidadeInicial.getBarbeiroId();

        if (barbeiroId == null || barbeiroId <= 0) {
            throw new IllegalStateException(
                    "A disponibilidade não possui um barbeiro válido."
            );
        }

        // Adquire o mesmo lock utilizado pelas operações de agendamento.
        // O lock permanece ativo até o encerramento desta transação.
        barbeiroService.buscarPorIdParaAgendamento(barbeiroId);

        // Segunda leitura: confirma que a disponibilidade ainda existe
        // depois da aquisição do lock.
        DiaDisponivel disponibilidade = repository.findById(id)
                .orElseThrow(() ->
                        new RecursoNaoEncontradoException(
                                "Disponibilidade não encontrada."
                        )
                );

        if (!barbeiroId.equals(disponibilidade.getBarbeiroId())) {
            throw new ConflitoNegocioException(
                    "O barbeiro da disponibilidade foi alterado durante a operação."
            );
        }

        repository.delete(disponibilidade);
    }

    @Transactional(readOnly = true)
    public List<DiaDisponivel> listarPorBarbeiro(Long barbeiroId) {

        if (barbeiroId == null || barbeiroId <= 0) {
            throw new IllegalArgumentException(
                    "Identificador do barbeiro inválido."
            );
        }

        Barbeiro barbeiro = barbeiroRepository
                .findById(barbeiroId)
                .orElseThrow(() ->
                        new RecursoNaoEncontradoException(
                                "Barbeiro não encontrado."
                        )
                );

        if (!Boolean.TRUE.equals(barbeiro.getAtivo())) {
            throw new IllegalArgumentException(
                    "Barbeiro inativo."
            );
        }

        return repository.findByBarbeiroId(barbeiroId);
    }

    @Transactional(readOnly = true)
    public List<DiaDisponivel> listarPorBarbeiro(
            Long barbeiroId,
            String usuario
    ) {

        if (barbeiroId == null || barbeiroId <= 0) {
            throw new IllegalArgumentException(
                    "Identificador do barbeiro inválido."
            );
        }

        Admin admin = validarUsuario(usuario);

        if ("FUNCIONARIO".equalsIgnoreCase(admin.getRole())) {

            if (admin.getBarbeiroId() == null
                    || !admin.getBarbeiroId().equals(barbeiroId)) {
                throw new AccessDeniedException(
                        "Você não pode consultar a disponibilidade de outro barbeiro."
                );
            }

        } else if (!"ADMIN".equalsIgnoreCase(admin.getRole())) {

            throw new AccessDeniedException(
                    "Perfil sem permissão."
            );
        }

        return repository.findByBarbeiroId(barbeiroId);
    }

    private void validarHorario(LocalTime horario) {

        if (horario.getSecond() != 0
                || horario.getNano() != 0
                || horario.getMinute() % 30 != 0) {
            throw new IllegalArgumentException(
                    "O horário deve respeitar intervalos de 30 minutos."
            );
        }

        if (horario.isBefore(INICIO_EXPEDIENTE)
                || !horario.isBefore(FIM_EXPEDIENTE)) {
            throw new IllegalArgumentException(
                    "O horário deve estar entre 08:00 e 18:30."
            );
        }
    }

    private Admin validarUsuario(String usuario) {

        if (usuario == null || usuario.isBlank()) {
            throw new AccessDeniedException(
                    "Usuário não autenticado."
            );
        }

        Admin admin = adminService.buscarPorUsuario(usuario);

        if (!Boolean.TRUE.equals(admin.getAtivo())) {
            throw new AccessDeniedException(
                    "Conta inativa."
            );
        }

        return admin;
    }

    private void validarAdmin(Admin admin) {

        if (!"ADMIN".equalsIgnoreCase(admin.getRole())) {
            throw new AccessDeniedException(
                    "Apenas administradores podem realizar esta operação."
            );
        }
    }
}
