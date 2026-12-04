
package com.barbearia.agendamentos.service;

import com.barbearia.agendamentos.entity.Admin;
import com.barbearia.agendamentos.entity.Agendamento;
import com.barbearia.agendamentos.entity.Barbeiro;
import com.barbearia.agendamentos.entity.Bloqueio;
import com.barbearia.agendamentos.entity.Cliente;
import com.barbearia.agendamentos.entity.DiaDisponivel;
import com.barbearia.agendamentos.entity.ModalidadeBloqueio;
import com.barbearia.agendamentos.entity.Servico;
import com.barbearia.agendamentos.exception.ConflitoNegocioException;
import com.barbearia.agendamentos.exception.RecursoNaoEncontradoException;
import com.barbearia.agendamentos.repository.AgendamentoRepository;
import com.barbearia.agendamentos.repository.BloqueioRepository;
import com.barbearia.agendamentos.repository.DiaDisponivelRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class AgendamentoService {

    private final AgendamentoRepository agendamentoRepository;
    private final BloqueioRepository bloqueioRepository;
    private final DiaDisponivelRepository diaDisponivelRepository;
    private final BarbeiroService barbeiroService;
    private final ServicoService servicoService;
    private final ClienteService clienteService;
    private final AdminService adminService;

    private static final LocalTime INICIO_EXPEDIENTE = LocalTime.of(8, 0);
    private static final LocalTime FIM_EXPEDIENTE = LocalTime.of(19, 0);

    private static final int GRADE_RESERVA_MINUTOS = 5;
    private static final int INTERVALO_LIBERACAO_MINUTOS = 30;

    // =========================================================
    // VALIDAÇÃO DO BARBEIRO
    // =========================================================

    private Barbeiro validarBarbeiroAtivo(Long barbeiroId) {

        if (barbeiroId == null || barbeiroId <= 0) {
            throw new IllegalArgumentException(
                    "O barbeiro informado é inválido."
            );
        }

        Barbeiro barbeiro = barbeiroService.buscarPorId(barbeiroId);

        if (!Boolean.TRUE.equals(barbeiro.getAtivo())) {
            throw new IllegalArgumentException(
                    "Este barbeiro não está disponível para agendamentos."
            );
        }

        return barbeiro;
    }

    // Validação do barbeiro com bloqueio transacional para novas reservas.
    private Barbeiro validarBarbeiroAtivoParaAgendamento(Long barbeiroId) {

        if (barbeiroId == null || barbeiroId <= 0) {
            throw new IllegalArgumentException(
                    "O barbeiro informado é inválido."
            );
        }

        Barbeiro barbeiro =
                barbeiroService.buscarPorIdParaAgendamento(barbeiroId);

        if (!Boolean.TRUE.equals(barbeiro.getAtivo())) {
            throw new IllegalArgumentException(
                    "Este barbeiro não está disponível para agendamentos."
            );
        }

        return barbeiro;
    }

    private Long buscarBarbeiroIdDaReserva(Long agendamentoId) {

        if (agendamentoId == null || agendamentoId <= 0) {
            throw new IllegalArgumentException(
                    "O identificador do agendamento é inválido."
            );
        }

        return agendamentoRepository
                .findBarbeiroIdByAgendamentoId(agendamentoId)
                .orElseThrow(() ->
                        new RecursoNaoEncontradoException(
                                "Agendamento não encontrado."
                        )
                );
    }

    /**
     * As operações que envolvem mais de um barbeiro sempre adquirem os locks
     * em ordem crescente de ID para impedir ciclos entre reagendamentos cruzados.
     */
    private void bloquearBarbeirosEmOrdem(Long... barbeiroIds) {

        List<Long> idsUnicos = new ArrayList<>();

        for (Long id : barbeiroIds) {
            if (id != null && !idsUnicos.contains(id)) {
                idsUnicos.add(id);
            }
        }

        idsUnicos.sort(Long::compareTo);

        idsUnicos.forEach(barbeiroService::buscarPorIdParaAgendamento);
    }

    // Validação da data.
    private void validarData(LocalDate data) {

        if (data == null) {
            throw new IllegalArgumentException(
                    "A data é obrigatória."
            );
        }

        if (data.isBefore(LocalDate.now())) {
            throw new IllegalArgumentException(
                    "Não é possível consultar ou realizar agendamentos em datas passadas."
            );
        }
    }

    // =========================================================
    // VALIDAÇÃO DA DURAÇÃO DO SERVIÇO
    // =========================================================

    private int validarServicoEObterDuracaoAgendamento(Servico servico) {

        if (servico == null) {
            throw new IllegalArgumentException(
                    "O serviço informado é inválido."
            );
        }

        if (!Boolean.TRUE.equals(servico.getAtivo())) {
            throw new IllegalArgumentException(
                    "Este serviço não está disponível para agendamento."
            );
        }

        Integer duracao = servico.getDuracaoMinutos();

        if (duracao == null || duracao <= 0 || duracao > 660) {
            throw new IllegalArgumentException(
                    "A duração do serviço deve estar entre 1 e 660 minutos."
            );
        }

        return duracao;
    }

    // =========================================================
    // HORÁRIOS DISPONÍVEIS
    // =========================================================

    public List<LocalTime> getHorariosDisponiveis(
            LocalDate data,
            Long barbeiroId,
            Long servicoId
    ) {

        validarData(data);

        validarBarbeiroAtivo(barbeiroId);

        if (servicoId == null || servicoId <= 0) {
            throw new IllegalArgumentException(
                    "O serviço informado é inválido."
            );
        }

        Servico servico = servicoService.buscarPorId(servicoId);
        ServicoService.validarOferta(servico, barbeiroId);

        int duracaoMinutos =
                validarServicoEObterDuracaoAgendamento(servico);

        List<DiaDisponivel> liberacoes =
                diaDisponivelRepository.findByDataAndBarbeiroId(
                        data,
                        barbeiroId
                );

        boolean diaInteiroLiberado = liberacoes.stream()
                .anyMatch(d -> d.getHorario() == null);

        Set<LocalTime> horariosLiberados = liberacoes.stream()
                .map(DiaDisponivel::getHorario)
                .filter(h -> h != null)
                .collect(Collectors.toSet());

        if (!ExpedienteSemanal.possuiExpediente(data)
                && !diaInteiroLiberado && horariosLiberados.isEmpty()) {
            return List.of();
        }

        LocalDateTime inicioDia = data.atStartOfDay();
        LocalDateTime fimDia = data.plusDays(1).atStartOfDay();

        List<Agendamento> agendamentosDoDia =
                agendamentoRepository
                        .findByBarbeiroIdAndDataHoraGreaterThanEqualAndDataHoraLessThanAndStatusNot(
                                barbeiroId,
                                inicioDia,
                                fimDia,
                                "CANCELADO"
                        );

        List<Bloqueio> bloqueiosDoDia =
                bloqueioRepository.findByDataAndBarbeiroId(
                        data,
                        barbeiroId
                );

        if (bloqueiosDoDia.stream()
                .anyMatch(b -> b.getHorario() == null)) {
            return List.of();
        }

        return gerarSlots(duracaoMinutos).stream()
                .filter(slot ->
                        ExpedienteSemanal.contem(data, slot, duracaoMinutos)
                                || diaInteiroLiberado
                                || possuiLiberacaoCompleta(
                                        slot,
                                        duracaoMinutos,
                                        horariosLiberados
                                )
                )
                .filter(slot -> {

                    LocalDateTime inicio = data.atTime(slot);
                    LocalDateTime fim =
                            inicio.plusMinutes(duracaoMinutos);

                    return !inicio.isBefore(LocalDateTime.now())
                            && !possuiConflitoAgendamento(
                                    inicio,
                                    fim,
                                    agendamentosDoDia
                            )
                            && !possuiConflitoBloqueio(
                                    inicio,
                                    fim,
                                    bloqueiosDoDia
                            );
                })
                .toList();
    }

    // =========================================================
    // VERIFICAÇÃO DAS LIBERAÇÕES
    // =========================================================

    private boolean possuiLiberacaoCompleta(
            LocalTime inicio,
            int duracaoMinutos,
            Set<LocalTime> horariosLiberados
    ) {

        LocalTime fim = inicio.plusMinutes(duracaoMinutos);
        if (!fim.isAfter(inicio)) return false;

        // Cada liberação existente representa 30 minutos, mesmo quando
        // o início da nova reserva está na grade de 5 minutos.
        LocalTime cursor = inicio;
        while (cursor.isBefore(fim)) {
            LocalTime cobertura = cursor;
            for (LocalTime liberado : horariosLiberados) {
                LocalTime fimLiberado = liberado.plusMinutes(INTERVALO_LIBERACAO_MINUTOS);
                if (!liberado.isAfter(cursor) && fimLiberado.isAfter(cobertura)) {
                    cobertura = fimLiberado;
                }
            }
            if (!cobertura.isAfter(cursor)) return false;
            cursor = cobertura;
        }
        return true;
    }

    // =========================================================
    // VERIFICAÇÃO DE CONFLITOS COM AGENDAMENTOS
    // =========================================================

    private boolean possuiConflitoAgendamento(
            LocalDateTime inicio,
            LocalDateTime fim,
            List<Agendamento> agendamentos
    ) {

        return agendamentos.stream().anyMatch(agendamento -> {

            LocalDateTime inicioExistente = agendamento.getDataHora();

            if (inicioExistente == null) {
                return true;
            }

            // A duração histórica da reserva prevalece sobre a duração
            // atual do serviço vinculado.
            Integer duracao = agendamento.getDuracaoMinutos();

            // Falha fechada: uma reserva sem snapshot válido é tratada
            // conservadoramente como conflito.
            if (duracao == null || duracao <= 0) {
                return true;
            }

            LocalDateTime fimExistente =
                    inicioExistente.plusMinutes(duracao);

            return inicioExistente.isBefore(fim)
                    && fimExistente.isAfter(inicio);
        });
    }

    // =========================================================
    // VERIFICAÇÃO DE CONFLITOS COM BLOQUEIOS
    // =========================================================

    private boolean possuiConflitoBloqueio(
            LocalDateTime inicio,
            LocalDateTime fim,
            List<Bloqueio> bloqueios
    ) {

        return bloqueios.stream().anyMatch(bloqueio -> {

            if (bloqueio.getHorario() == null) {
                return true;
            }

            LocalDateTime inicioBloqueio =
                    bloqueio.getData().atTime(bloqueio.getHorario());

            LocalTime fimLocal = bloqueio.getFimHorario() == null
                    ? bloqueio.getHorario().plusMinutes(INTERVALO_LIBERACAO_MINUTOS)
                    : bloqueio.getFimHorario();

            LocalDateTime fimBloqueio =
                    bloqueio.getData().atTime(fimLocal);

            return inicioBloqueio.isBefore(fim)
                    && fimBloqueio.isAfter(inicio);
        });
    }

    // =========================================================
    // VALIDAÇÃO DO HORÁRIO
    // =========================================================

    private void validarHorario(
            LocalDateTime dataHora,
            Servico servico
    ) {

        if (dataHora == null) {
            throw new IllegalArgumentException(
                    "Data e horário são obrigatórios."
            );
        }

        if (dataHora.isBefore(LocalDateTime.now())) {
            throw new IllegalArgumentException(
                    "Não é possível agendar em uma data ou horário passado."
            );
        }

        if (!ExpedienteSemanal.inicioReservaValido(dataHora.toLocalTime())) {

            throw new IllegalArgumentException(
                    "O horário deve pertencer à grade de agendamento."
            );
        }

        int duracaoMinutos =
                validarServicoEObterDuracaoAgendamento(servico);

        LocalTime horario = dataHora.toLocalTime();

        if (horario.isBefore(INICIO_EXPEDIENTE)
                || !horario.isBefore(FIM_EXPEDIENTE)) {

            throw new IllegalArgumentException(
                    "O horário está fora do expediente."
            );
        }

        LocalDateTime fim = dataHora.plusMinutes(duracaoMinutos);

        if (!fim.toLocalDate().equals(dataHora.toLocalDate())
                || fim.toLocalTime().isAfter(FIM_EXPEDIENTE)) {

            throw new IllegalArgumentException(
                    "O atendimento ultrapassa o horário de expediente."
            );
        }
    }

    // =========================================================
    // VALIDAÇÃO DA DISPONIBILIDADE
    // =========================================================

    private void validarDisponibilidade(
            LocalDateTime dataHora,
            Long barbeiroId,
            int duracaoMinutos
    ) {

        LocalDate data = dataHora.toLocalDate();
        if (ExpedienteSemanal.contem(data, dataHora.toLocalTime(), duracaoMinutos)) {
            return;
        }

        List<DiaDisponivel> liberacoes =
                diaDisponivelRepository.findByDataAndBarbeiroId(
                        data,
                        barbeiroId
                );

        boolean diaInteiroLiberado = liberacoes.stream()
                .anyMatch(d -> d.getHorario() == null);

        if (diaInteiroLiberado) {
            return;
        }

        Set<LocalTime> horariosLiberados = liberacoes.stream()
                .map(DiaDisponivel::getHorario)
                .filter(h -> h != null)
                .collect(Collectors.toSet());

        boolean horarioLiberado = possuiLiberacaoCompleta(
                dataHora.toLocalTime(),
                duracaoMinutos,
                horariosLiberados
        );

        if (!horarioLiberado) {
            throw new IllegalArgumentException(
                    "Este horário não foi totalmente liberado pelo barbeiro."
            );
        }
    }

    // =========================================================
    // VALIDAÇÃO DOS BLOQUEIOS E AGENDAMENTOS
    // =========================================================

    private void validarConflitos(
            LocalDateTime inicio,
            LocalDateTime fim,
            Long barbeiroId
    ) {

        LocalDate data = inicio.toLocalDate();

        List<Bloqueio> bloqueios =
                bloqueioRepository.findByDataAndBarbeiroId(
                        data,
                        barbeiroId
                );

        if (possuiConflitoBloqueio(inicio, fim, bloqueios)) {
            throw new ConflitoNegocioException(
                    "Este horário está bloqueado pelo administrador."
            );
        }

        LocalDateTime inicioDia = data.atStartOfDay();
        LocalDateTime fimDia = data.plusDays(1).atStartOfDay();

        List<Agendamento> agendamentos =
                agendamentoRepository
                        .findByBarbeiroIdAndDataHoraGreaterThanEqualAndDataHoraLessThanAndStatusNot(
                                barbeiroId,
                                inicioDia,
                                fimDia,
                                "CANCELADO"
                        );

        if (possuiConflitoAgendamento(inicio, fim, agendamentos)) {
            throw new ConflitoNegocioException(
                    "Horário indisponível para este barbeiro."
            );
        }
    }

    // =========================================================
    // AGENDAR
    // =========================================================

    /**
     * Mantém a criação do cliente e da reserva na mesma transação.
     * Se a validação da reserva falhar, o cliente novo também sofre rollback.
     */
    @Transactional
    public Agendamento agendarParaCliente(
            String nomeCliente,
            String telefoneCliente,
            Long barbeiroId,
            Long servicoId,
            LocalDateTime dataHora
    ) {

        Cliente cliente = clienteService.buscarOuCriarPorTelefone(
                nomeCliente,
                telefoneCliente
        );

        return agendar(
                cliente.getId(),
                barbeiroId,
                servicoId,
                dataHora
        );
    }

    @Transactional
    public Agendamento agendar(
            Long clienteId,
            Long barbeiroId,
            Long servicoId,
            LocalDateTime dataHora
    ) {

        if (clienteId == null || clienteId <= 0) {
            throw new IllegalArgumentException(
                    "O cliente informado é inválido."
            );
        }

        Barbeiro barbeiro =
                validarBarbeiroAtivoParaAgendamento(barbeiroId);

        if (servicoId == null || servicoId <= 0) {
            throw new IllegalArgumentException(
                    "O serviço informado é inválido."
            );
        }

        Servico servico = servicoService.buscarPorId(servicoId);
        ServicoService.validarOferta(servico, barbeiroId);
        Cliente cliente = clienteService.buscarPorId(clienteId);

        int duracaoMinutos =
                validarServicoEObterDuracaoAgendamento(servico);

        validarHorario(dataHora, servico);

        validarDisponibilidade(
                dataHora,
                barbeiroId,
                duracaoMinutos
        );

        LocalDateTime fim = dataHora.plusMinutes(duracaoMinutos);

        validarConflitos(dataHora, fim, barbeiroId);

        Agendamento agendamento = new Agendamento();

        agendamento.setCliente(cliente);
        agendamento.setBarbeiro(barbeiro);
        agendamento.setServico(servico);
        agendamento.setDataHora(dataHora);
        agendamento.setDuracaoMinutos(duracaoMinutos);
        agendamento.setStatus("AGENDADO");

        return agendamentoRepository.save(agendamento);
    }

    // =========================================================
    // DIAS BLOQUEADOS
    // =========================================================

    public List<LocalDate> getDiasBloqueados(Long barbeiroId) {

        validarBarbeiroAtivo(barbeiroId);

        return bloqueioRepository.findByBarbeiroIdAndDataGreaterThanEqual(
                        barbeiroId,
                        LocalDate.now()
                )
                .stream()
                .filter(bloqueio ->
                        bloqueio.getHorario() == null
                                || bloqueio.getModalidade()
                                == ModalidadeBloqueio.DIA_INTEIRO
                )
                .map(Bloqueio::getData)
                .toList();
    }

    // =========================================================
    // GERADOR DE HORÁRIOS
    // =========================================================

    private List<LocalTime> gerarSlots(int duracaoMinutos) {
        List<LocalTime> slots = new ArrayList<>();
        LocalTime atual = INICIO_EXPEDIENTE;
        while (atual.isBefore(FIM_EXPEDIENTE)
                && !atual.plusMinutes(duracaoMinutos).isAfter(FIM_EXPEDIENTE)
                && atual.plusMinutes(duracaoMinutos).isAfter(atual)) {
            slots.add(atual);
            atual = atual.plusMinutes(GRADE_RESERVA_MINUTOS);
        }
        return slots;
    }

    // =========================================================
    // LISTAGENS
    // =========================================================

    public List<Agendamento> listarPorBarbeiro(Long barbeiroId) {

        if (barbeiroId == null || barbeiroId <= 0) {
            throw new IllegalArgumentException(
                    "O barbeiro informado é inválido."
            );
        }

        return agendamentoRepository.findByBarbeiroId(barbeiroId);
    }

    public List<Agendamento> listarTodos() {
        return agendamentoRepository.findAll();
    }

    public List<Agendamento> listarPermitidos(String usuario) {

        Admin admin = adminService.buscarPorUsuario(usuario);

        if (!Boolean.TRUE.equals(admin.getAtivo())) {
            throw new AccessDeniedException("Conta inativa.");
        }

        if ("ADMIN".equalsIgnoreCase(admin.getRole()) && admin.getBarbeiroId() == null) {
            return listarTodos();
        }

        if ("FUNCIONARIO".equalsIgnoreCase(admin.getRole()) || "ADMIN".equalsIgnoreCase(admin.getRole())) {

            if (admin.getBarbeiroId() == null) {
                throw new AccessDeniedException(
                        "Funcionário sem barbeiro associado."
                );
            }

            return listarPorBarbeiro(admin.getBarbeiroId());
        }

        throw new AccessDeniedException(
                "Perfil sem permissão."
        );
    }

    // =========================================================
    // BUSCAR POR ID
    // =========================================================

    public Agendamento buscarPorId(Long id) {

        if (id == null || id <= 0) {
            throw new IllegalArgumentException(
                    "O identificador do agendamento é inválido."
            );
        }

        return agendamentoRepository.findById(id)
                .orElseThrow(() ->
                        new RecursoNaoEncontradoException(
                                "Agendamento não encontrado."
                        )
                );
    }

    // =========================================================
    // REAGENDAR
    // =========================================================

    @Transactional
    public Agendamento reagendar(
            Long idAntigo,
            Long barbeiroId,
            Long servicoId,
            LocalDateTime novaDataHora,
            String usuario
    ) {

        Long barbeiroAntigoId = buscarBarbeiroIdDaReserva(idAntigo);

        bloquearBarbeirosEmOrdem(barbeiroAntigoId, barbeiroId);

        // Recarrega o status depois dos locks: outra operação serializada pode
        // ter cancelado a reserva enquanto este reagendamento aguardava.
        Agendamento antigo = buscarPorId(idAntigo);

        Long barbeiroAtualId = antigo.getBarbeiro().getId();

        validarAcessoAoBarbeiro(usuario, barbeiroAtualId);

        // Não adquirir novos locks fora da ordem crescente se a reserva mudou
        // enquanto esta operação aguardava. A transação é abortada para retry.
        if (!barbeiroAntigoId.equals(barbeiroAtualId)) {
            throw new ConflitoNegocioException(
                    "O barbeiro do agendamento foi alterado. Atualize a tela e tente novamente."
            );
        }

        validarAcessoAoBarbeiro(usuario, barbeiroId);

        if ("CANCELADO".equalsIgnoreCase(antigo.getStatus())) {
            throw new ConflitoNegocioException(
                    "Não é possível reagendar um agendamento cancelado."
            );
        }

        antigo.setStatus("CANCELADO");
        agendamentoRepository.save(antigo);

        return agendar(
                antigo.getCliente().getId(),
                barbeiroId,
                servicoId,
                novaDataHora
        );
    }

    // =========================================================
    // CANCELAR
    // =========================================================

    @Transactional
    public Agendamento cancelar(Long id, String usuario) {

        Long barbeiroBloqueadoId = buscarBarbeiroIdDaReserva(id);

        bloquearBarbeirosEmOrdem(barbeiroBloqueadoId);

        // A leitura definitiva ocorre após o lock, para observar cancelamentos
        // anteriores confirmados enquanto esta operação aguardava.
        Agendamento agendamento = buscarPorId(id);

        Long barbeiroAtualId = agendamento.getBarbeiro().getId();

        validarAcessoAoBarbeiro(usuario, barbeiroAtualId);

        if (!barbeiroBloqueadoId.equals(barbeiroAtualId)) {
            throw new ConflitoNegocioException(
                    "O barbeiro do agendamento foi alterado. Atualize a tela e tente novamente."
            );
        }

        if ("CANCELADO".equalsIgnoreCase(agendamento.getStatus())) {
            throw new ConflitoNegocioException(
                    "Este agendamento já está cancelado."
            );
        }

        agendamento.setStatus("CANCELADO");

        return agendamentoRepository.save(agendamento);
    }

    // =========================================================
    // CONTROLE DE ACESSO
    // =========================================================

    public void validarAcessoAoBarbeiro(
            String usuario,
            Long barbeiroId
    ) {

        Admin admin = adminService.buscarPorUsuario(usuario);

        if (!Boolean.TRUE.equals(admin.getAtivo())) {
            throw new AccessDeniedException("Conta inativa.");
        }

        if ("ADMIN".equalsIgnoreCase(admin.getRole()) && admin.getBarbeiroId() == null) {
            return;
        }

        if ("FUNCIONARIO".equalsIgnoreCase(admin.getRole()) || "ADMIN".equalsIgnoreCase(admin.getRole())) {

            if (admin.getBarbeiroId() == null
                    || !admin.getBarbeiroId().equals(barbeiroId)) {

                throw new AccessDeniedException(
                        "Você não tem permissão para acessar os agendamentos deste barbeiro."
                );
            }

            return;
        }

        throw new AccessDeniedException(
                "Perfil sem permissão."
        );
    }
}
