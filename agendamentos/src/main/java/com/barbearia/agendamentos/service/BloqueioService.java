
package com.barbearia.agendamentos.service;

import com.barbearia.agendamentos.dto.AgendamentoAfetadoDTO;
import com.barbearia.agendamentos.dto.BloqueioAdminResponseDTO;
import com.barbearia.agendamentos.dto.BloqueioRequestDTO;
import com.barbearia.agendamentos.entity.*;
import com.barbearia.agendamentos.exception.ConflitoNegocioException;
import com.barbearia.agendamentos.exception.RecursoNaoEncontradoException;
import com.barbearia.agendamentos.repository.*;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.List;

@Service
public class BloqueioService {

    private static final LocalTime ABERTURA = LocalTime.of(8, 0);
    private static final LocalTime FECHAMENTO = LocalTime.of(19, 0);

    private final BloqueioRepository repository;
    private final BarbeiroRepository barbeiroRepository;
    private final AgendamentoRepository agendamentoRepository;
    private final BloqueioAgendamentoAfetadoRepository afetadosRepository;

    public BloqueioService(
            BloqueioRepository repository,
            BarbeiroRepository barbeiroRepository,
            AgendamentoRepository agendamentoRepository,
            BloqueioAgendamentoAfetadoRepository afetadosRepository
    ) {
        this.repository = repository;
        this.barbeiroRepository = barbeiroRepository;
        this.agendamentoRepository = agendamentoRepository;
        this.afetadosRepository = afetadosRepository;
    }

    // Os endpoints usam estes métodos com escopo verificado a partir da autenticação.
    @Transactional(readOnly = true)
    public List<BloqueioAdminResponseDTO> listarPorData(LocalDate data, Long escopo) {
        if (escopo == null) return listarPorData(data);
        return repository.findByDataAndBarbeiroId(data, escopo).stream()
                .map(BloqueioAdminResponseDTO::fromEntity).toList();
    }

    @Transactional(readOnly = true)
    public List<BloqueioAdminResponseDTO> listarTodos(Long escopo) {
        if (escopo == null) return listarTodos();
        return repository.findByBarbeiroIdOrderByDataDescHorarioAsc(escopo).stream()
                .map(BloqueioAdminResponseDTO::fromEntity).toList();
    }

    private void exigirEscopoBloqueio(Long id, Long escopo) {
        if (escopo == null) return;
        // Não revela existência de registros alheios.
        if (repository.findById(id).filter(b -> escopo.equals(b.getBarbeiroId())).isEmpty())
            throw new org.springframework.security.access.AccessDeniedException("Bloqueio fora da sua agenda.");
    }

    @Transactional
    public void deletar(Long id, Long escopo) {
        exigirEscopoBloqueio(id, escopo);
        deletar(id);
    }

    @Transactional(readOnly = true)
    public List<AgendamentoAfetadoDTO> listarAfetados(Long id, Long escopo) {
        exigirEscopoBloqueio(id, escopo);
        return listarAfetados(id);
    }

    @Transactional
    public void atualizarContato(Long id, Long agendamentoId, BloqueioContatoStatus status, Long escopo) {
        exigirEscopoBloqueio(id, escopo);
        atualizarContato(id, agendamentoId, status);
    }

    @Transactional
    public List<AgendamentoAfetadoDTO> visualizarAfetados(
            BloqueioRequestDTO request
    ) {

        Intervalo intervalo = validar(request);

        bloquearBarbeiro(request.barbeiroId());

        validarSemSobreposicao(
                request.barbeiroId(),
                request.data(),
                intervalo
        );

        return buscarAfetados(request, intervalo)
                .stream()
                .map(AgendamentoAfetadoDTO::daReserva)
                .toList();
    }

    @Transactional
    public BloqueioAdminResponseDTO criar(BloqueioRequestDTO request) {

        Intervalo intervalo = validar(request);

        Barbeiro barbeiro = bloquearBarbeiro(request.barbeiroId());

        // A linha do barbeiro já está bloqueada; a verificação e a gravação
        // ficam serializadas mesmo quando duas requisições tentam criar
        // intervalos conflitantes ao mesmo tempo.
        validarSemSobreposicao(
                barbeiro.getId(),
                request.data(),
                intervalo
        );

        List<Agendamento> afetados =
                buscarAfetados(request, intervalo);

        Bloqueio bloqueio = new Bloqueio();

        bloqueio.setData(request.data());
        bloqueio.setBarbeiroId(barbeiro.getId());
        bloqueio.setHorario(intervalo.inicio());
        bloqueio.setFimHorario(intervalo.fim());
        bloqueio.setModalidade(request.modalidade());

        bloqueio.setTurno(
                request.modalidade() == ModalidadeBloqueio.TURNO
                        ? request.turno()
                        : null
        );

        bloqueio.setMotivo(request.motivo());

        bloqueio = repository.saveAndFlush(bloqueio);

        Bloqueio salvo = bloqueio;

        afetados.forEach(agendamento -> {

            BloqueioAgendamentoAfetado vinculo =
                    new BloqueioAgendamentoAfetado();

            vinculo.setBloqueio(salvo);
            vinculo.setAgendamento(agendamento);

            afetadosRepository.save(vinculo);
        });

        return resposta(
                bloqueio,
                afetadosRepository.findByBloqueioId(bloqueio.getId())
                        .stream()
                        .map(AgendamentoAfetadoDTO::doVinculo)
                        .toList()
        );
    }

    @Transactional(readOnly = true)
    public List<BloqueioAdminResponseDTO> listarPorData(LocalDate data) {

        if (data == null) {
            throw new IllegalArgumentException(
                    "A data é obrigatória."
            );
        }

        return repository.findByData(data)
                .stream()
                .map(BloqueioAdminResponseDTO::fromEntity)
                .toList();
    }

    @Transactional
    public void deletar(Long id) {

        validarIdBloqueio(id);

        if (!repository.existsById(id)) {
            throw new RecursoNaoEncontradoException(
                    "Bloqueio não encontrado."
            );
        }

        if (afetadosRepository.existsByBloqueioId(id)) {
            throw new ConflitoNegocioException(
                    "O bloqueio possui acompanhamento de clientes e não pode ser removido."
            );
        }

        repository.deleteById(id);
    }

    @Transactional(readOnly = true)
    public List<BloqueioAdminResponseDTO> listarTodos() {

        return repository.findAllByOrderByDataDescHorarioAsc()
                .stream()
                .map(BloqueioAdminResponseDTO::fromEntity)
                .toList();
    }

    @Transactional(readOnly = true)
    public List<AgendamentoAfetadoDTO> listarAfetados(
            Long bloqueioId
    ) {

        validarIdBloqueio(bloqueioId);

        if (!repository.existsById(bloqueioId)) {
            throw new RecursoNaoEncontradoException(
                    "Bloqueio não encontrado."
            );
        }

        return afetadosRepository.findByBloqueioId(bloqueioId)
                .stream()
                .map(AgendamentoAfetadoDTO::doVinculo)
                .toList();
    }

    @Transactional
    public void atualizarContato(
            Long bloqueioId,
            Long agendamentoId,
            BloqueioContatoStatus status
    ) {

        validarIdBloqueio(bloqueioId);

        if (agendamentoId == null || agendamentoId <= 0) {
            throw new IllegalArgumentException(
                    "Identificador do agendamento inválido."
            );
        }

        if (status == null
                || status == BloqueioContatoStatus.PENDENTE_CONTATO) {

            throw new IllegalArgumentException(
                    "Informe uma situação de contato válida."
            );
        }

        BloqueioAgendamentoAfetado vinculo = afetadosRepository
                .findByBloqueioIdAndAgendamentoId(
                        bloqueioId,
                        agendamentoId
                )
                .orElseThrow(() ->
                        new RecursoNaoEncontradoException(
                                "Agendamento afetado não encontrado."
                        )
                );

        vinculo.setStatus(status);

        afetadosRepository.save(vinculo);
    }

    private List<Agendamento> buscarAfetados(
            BloqueioRequestDTO request,
            Intervalo intervalo
    ) {

        LocalDateTime inicio =
                request.data().atTime(intervalo.inicio());

        LocalDateTime fim =
                request.data().atTime(intervalo.fim());

        return agendamentoRepository
                .findByBarbeiroIdAndDataHoraGreaterThanEqualAndDataHoraLessThanAndStatusNot(
                        request.barbeiroId(),
                        request.data().atStartOfDay(),
                        request.data().plusDays(1).atStartOfDay(),
                        "CANCELADO"
                )
                .stream()
                .filter(agendamento -> {

                    LocalDateTime inicioAgendamento =
                            agendamento.getDataHora();

                    Integer duracao =
                            agendamento.getDuracaoMinutos();

                    // Dados históricos inválidos são tratados conservadoramente:
                    // a reserva será incluída no acompanhamento do bloqueio.
                    if (inicioAgendamento == null
                            || duracao == null
                            || duracao <= 0) {
                        return true;
                    }

                    LocalDateTime fimAgendamento =
                            inicioAgendamento.plusMinutes(duracao);

                    // Intervalos semiabertos: horários adjacentes
                    // não se sobrepõem.
                    return inicioAgendamento.isBefore(fim)
                            && fimAgendamento.isAfter(inicio);
                })
                .toList();
    }

    private Barbeiro bloquearBarbeiro(Long id) {

        if (id == null || id <= 0) {
            throw new IllegalArgumentException(
                    "É necessário selecionar um barbeiro existente."
            );
        }

        return barbeiroRepository.findByIdForUpdate(id)
                .orElseThrow(() ->
                        new RecursoNaoEncontradoException(
                                "Barbeiro não encontrado."
                        )
                );
    }

    private void validarSemSobreposicao(
            Long barbeiroId,
            LocalDate data,
            Intervalo novoIntervalo
    ) {

        boolean sobreposto =
                repository.findByDataAndBarbeiroId(data, barbeiroId)
                        .stream()
                        .anyMatch(existente -> {

                            LocalTime inicioExistente =
                                    existente.getHorario() == null
                                            ? ABERTURA
                                            : existente.getHorario();

                            LocalTime fimExistente =
                                    existente.getHorario() == null
                                            ? FECHAMENTO
                                            : existente.getFimHorario() == null
                                                    ? existente.getHorario()
                                                            .plusMinutes(30)
                                                    : existente.getFimHorario();

                            // Intervalos semiabertos:
                            // horários adjacentes não se sobrepõem.
                            return inicioExistente.isBefore(
                                    novoIntervalo.fim()
                            ) && fimExistente.isAfter(
                                    novoIntervalo.inicio()
                            );
                        });

        if (sobreposto) {
            throw new ConflitoNegocioException(
                    "Já existe um bloqueio que se sobrepõe a este intervalo para o barbeiro e a data informados."
            );
        }
    }

    private Intervalo validar(BloqueioRequestDTO request) {

        if (request == null
                || request.data() == null
                || request.barbeiroId() == null
                || request.modalidade() == null) {

            throw new IllegalArgumentException(
                    "Data, barbeiro e modalidade são obrigatórios."
            );
        }

        if (request.barbeiroId() <= 0) {
            throw new IllegalArgumentException(
                    "O barbeiro informado é inválido."
            );
        }

        LocalTime inicio;
        LocalTime fim;

        switch (request.modalidade()) {

            case HORARIO -> {

                inicio = request.inicio();
                fim = request.fim();

                if (inicio == null
                        || fim == null
                        || !inicio.isBefore(fim)
                        || inicio.isBefore(ABERTURA)
                        || fim.isAfter(FECHAMENTO)
                        || !ExpedienteSemanal.inicioValido(inicio)
                        || !ExpedienteSemanal.fimBloqueioValido(fim)
                        || java.time.Duration.between(inicio, fim)
                                .toMinutes() < 30) {

                    throw new IllegalArgumentException(
                            "O intervalo deve ter ao menos 30 minutos, alinhar à grade de horários e estar entre 08:00 e 19:00."
                    );
                }
            }

            case TURNO -> {

                if ("MANHA".equals(request.turno())) {

                    inicio = LocalTime.of(8, 0);
                    fim = LocalTime.of(12, 0);

                } else if ("TARDE".equals(request.turno())) {

                    inicio = LocalTime.NOON;
                    fim = FECHAMENTO;

                } else {

                    throw new IllegalArgumentException(
                            "Turno deve ser MANHA ou TARDE."
                    );
                }
            }

            case DIA_INTEIRO -> {

                inicio = ABERTURA;
                fim = FECHAMENTO;
            }

            default -> throw new IllegalArgumentException(
                    "Modalidade de bloqueio inválida."
            );
        }

        return new Intervalo(inicio, fim);
    }

    private void validarIdBloqueio(Long id) {

        if (id == null || id <= 0) {
            throw new IllegalArgumentException(
                    "Identificador do bloqueio inválido."
            );
        }
    }

    private BloqueioAdminResponseDTO resposta(
            Bloqueio bloqueio,
            List<AgendamentoAfetadoDTO> afetados
    ) {

        return new BloqueioAdminResponseDTO(
                bloqueio.getId(),
                bloqueio.getData(),
                bloqueio.getHorario(),
                bloqueio.getFimHorario(),
                bloqueio.getModalidade().name(),
                bloqueio.getTurno(),
                bloqueio.getBarbeiroId(),
                bloqueio.getMotivo(),
                afetados
        );
    }

    private record Intervalo(LocalTime inicio, LocalTime fim) {
    }
}
