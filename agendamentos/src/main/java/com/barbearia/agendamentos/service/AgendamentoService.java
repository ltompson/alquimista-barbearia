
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

import static com.barbearia.agendamentos.service.RegrasDisponibilidade.*;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.ZoneId;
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

        return calcularHorarios(data, duracaoMinutos,
                diaDisponivelRepository.findByDataAndBarbeiroId(data, barbeiroId),
                agendamentoRepository.findByBarbeiroIdAndDataHoraGreaterThanEqualAndDataHoraLessThanAndStatusNot(
                        barbeiroId, data.atStartOfDay(), data.plusDays(1).atStartOfDay(), "CANCELADO"),
                bloqueioRepository.findByDataAndBarbeiroId(data, barbeiroId), LocalDateTime.now());
    }

    /** Consulta limitada a um mês, com três consultas por intervalo, sem N+1 por dia. */
    @Transactional(readOnly = true)
    public List<LocalDate> getDiasSemHorarios(LocalDate inicio, LocalDate fim,
            Long barbeiroId, Long servicoId) {
        if (inicio == null || fim == null || fim.isBefore(inicio)
                || java.time.temporal.ChronoUnit.DAYS.between(inicio, fim) > 30) {
            throw new IllegalArgumentException("Consulte um intervalo de até 31 dias.");
        }
        validarBarbeiroAtivo(barbeiroId);
        if (servicoId == null || servicoId <= 0) throw new IllegalArgumentException("Serviço inválido.");
        Servico servico = servicoService.buscarPorId(servicoId);
        ServicoService.validarOferta(servico, barbeiroId);
        int duracao = validarServicoEObterDuracaoAgendamento(servico);
        LocalDateTime agora = LocalDateTime.now();
        LocalDate primeiro = inicio.isBefore(agora.toLocalDate()) ? agora.toLocalDate() : inicio;
        if (fim.isBefore(primeiro)) return List.of();
        var liberacoes = diaDisponivelRepository.findByBarbeiroIdAndDataBetween(barbeiroId, primeiro, fim)
                .stream().collect(Collectors.groupingBy(DiaDisponivel::getData));
        var bloqueios = bloqueioRepository.findByBarbeiroIdAndDataBetween(barbeiroId, primeiro, fim)
                .stream().collect(Collectors.groupingBy(Bloqueio::getData));
        var reservas = agendamentoRepository
                .findByBarbeiroIdAndDataHoraGreaterThanEqualAndDataHoraLessThanAndStatusNot(
                        barbeiroId, primeiro.atStartOfDay(), fim.plusDays(1).atStartOfDay(), "CANCELADO")
                .stream().collect(Collectors.groupingBy(a -> a.getDataHora().toLocalDate()));
        return primeiro.datesUntil(fim.plusDays(1))
                .filter(d -> calcularHorarios(d, duracao, liberacoes.getOrDefault(d, List.of()),
                        reservas.getOrDefault(d, List.of()), bloqueios.getOrDefault(d, List.of()), agora).isEmpty())
                .toList();
    }

    private List<LocalTime> calcularHorarios(LocalDate data, int duracaoMinutos,
            List<DiaDisponivel> liberacoes, List<Agendamento> agendamentosDoDia,
            List<Bloqueio> bloqueiosDoDia, LocalDateTime agora) {
        boolean diaInteiroLiberado = liberacoes.stream().anyMatch(d -> d.getHorario() == null);
        Set<LocalTime> horariosLiberados = liberacoes.stream().map(DiaDisponivel::getHorario)
                .filter(h -> h != null).collect(Collectors.toSet());

        if (bloqueiosDoDia.stream()
                .anyMatch(b -> b.getHorario() == null)) {
            return List.of();
        }

        return gerarSlots(data, duracaoMinutos, diaInteiroLiberado, horariosLiberados).stream()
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

                    return !inicio.isBefore(agora)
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

        return agendarParaCliente(nomeCliente, telefoneCliente, barbeiroId, servicoId, dataHora, null);
    }

    @Transactional
    public Agendamento agendarParaCliente(String nomeCliente, String telefoneCliente,
            Long barbeiroId, Long servicoId, LocalDateTime dataHora, Integer frequenciaRetornoDias) {
        validarFrequenciaRetorno(frequenciaRetornoDias);
        Cliente cliente = clienteService.buscarOuCriarPorTelefone(nomeCliente, telefoneCliente);
        return agendar(cliente.getId(), barbeiroId, servicoId, dataHora, frequenciaRetornoDias);
    }

    @Transactional
    public Agendamento agendar(
            Long clienteId,
            Long barbeiroId,
            Long servicoId,
            LocalDateTime dataHora
    ) {

        return agendar(clienteId, barbeiroId, servicoId, dataHora, null);
    }

    @Transactional
    public Agendamento agendar(Long clienteId, Long barbeiroId, Long servicoId,
            LocalDateTime dataHora, Integer frequenciaRetornoDias) {
        validarFrequenciaRetorno(frequenciaRetornoDias);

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
        agendamento.setFrequenciaRetornoDias(frequenciaRetornoDias);

        return agendamentoRepository.save(agendamento);
    }

    static void validarFrequenciaRetorno(Integer dias) {
        if (dias != null && dias != 15 && dias != 20 && dias != 30) {
            throw new IllegalArgumentException("Frequência de retorno deve ser 15, 20 ou 30 dias.");
        }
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

        validarComparecimentoPendente(antigo);
        antigo.setStatus("CANCELADO");
        agendamentoRepository.save(antigo);

        return agendar(
                antigo.getCliente().getId(),
                barbeiroId,
                servicoId,
                novaDataHora,
                antigo.getFrequenciaRetornoDias()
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

        validarComparecimentoPendente(agendamento);
        agendamento.setStatus("CANCELADO");

        return agendamentoRepository.save(agendamento);
    }

    // =========================================================
    // COMPARECIMENTO E CARTÃO FIDELIDADE
    // =========================================================

    private static void validarComparecimentoPendente(Agendamento agendamento) {
        if (!"PENDENTE".equals(agendamento.getComparecimento())) {
            throw new ConflitoNegocioException("Este atendimento já possui comparecimento registrado.");
        }
    }

    /**
     * Uma decisão por agendamento, serializada com cancelamentos e reagendamentos.
     * O cliente também é bloqueado para evitar resgates concorrentes entre barbeiros.
     */
    @Transactional
    public Agendamento registrarComparecimento(Long id, String decisao, boolean resgate, String usuario) {
        if (!"REALIZADO".equals(decisao) && !"NAO_REALIZADO".equals(decisao)) {
            throw new IllegalArgumentException("Informe se o atendimento foi realizado ou não.");
        }
        if (resgate && !"REALIZADO".equals(decisao)) {
            throw new IllegalArgumentException("Somente um atendimento realizado pode ser um resgate.");
        }
        Long barbeiroId = buscarBarbeiroIdDaReserva(id);
        bloquearBarbeirosEmOrdem(barbeiroId);
        Agendamento a = buscarPorId(id);
        validarAcessoAoBarbeiro(usuario, a.getBarbeiro().getId());
        if (!barbeiroId.equals(a.getBarbeiro().getId()) || !"AGENDADO".equals(a.getStatus())) {
            throw new ConflitoNegocioException("A reserva não está disponível para confirmação.");
        }
        LocalDateTime agora = LocalDateTime.now(ZoneId.of("America/Fortaleza"))
                .truncatedTo(java.time.temporal.ChronoUnit.MICROS);
        if (a.getDataHora().plusMinutes(a.getDuracaoMinutos()).isAfter(agora)) {
            throw new ConflitoNegocioException("Aguarde o término do horário reservado.");
        }
        // Repetição da mesma decisão não gera novo crédito.
        if (decisao.equals(a.getComparecimento()) && resgate == a.isResgateFidelidade()) return a;
        validarComparecimentoPendente(a);
        clienteService.bloquearParaFidelidade(a.getCliente().getId());
        if (resgate && com.barbearia.agendamentos.dto.CartaoFidelidadeDTO.saldo(
                agendamentoRepository.findByClienteId(a.getCliente().getId())) < com.barbearia.agendamentos.dto.CartaoFidelidadeDTO.CARIMBOS_POR_RECOMPENSA) {
            throw new ConflitoNegocioException("O cliente ainda não possui um corte gratuito disponível.");
        }
        a.setComparecimento(decisao);
        a.setResgateFidelidade(resgate);
        a.setComparecimentoEm(agora);
        a.setComparecimentoPor(usuario);
        return agendamentoRepository.save(a);
    }

    /** Correção explícita, restrita a administradores dentro do seu escopo. */
    @Transactional
    public Agendamento corrigirComparecimento(Long id, String decisao, boolean resgate,
            LocalDateTime esperadoEm, String motivo, String usuario) {
        Admin admin = adminService.buscarPorUsuario(usuario);
        if (!Boolean.TRUE.equals(admin.getAtivo()) || !"ADMIN".equalsIgnoreCase(admin.getRole())) {
            throw new AccessDeniedException("Somente um administrador pode corrigir comparecimento.");
        }
        if (!"REALIZADO".equals(decisao) && !"NAO_REALIZADO".equals(decisao)
                || resgate && !"REALIZADO".equals(decisao)) {
            throw new IllegalArgumentException("Informe uma decisão válida.");
        }
        if (motivo == null || motivo.strip().length() < 10 || motivo.strip().length() > 500 || esperadoEm == null) {
            throw new IllegalArgumentException("Informe o motivo da correção (10 a 500 caracteres) e atualize a agenda.");
        }
        Long barbeiroId = buscarBarbeiroIdDaReserva(id);
        if (admin.getBarbeiroId() != null && !admin.getBarbeiroId().equals(barbeiroId)) {
            throw new AccessDeniedException("Atendimento fora do seu escopo.");
        }
        bloquearBarbeirosEmOrdem(barbeiroId);
        Agendamento a = buscarPorId(id);
        LocalDateTime agora = LocalDateTime.now(ZoneId.of("America/Fortaleza"))
                .truncatedTo(java.time.temporal.ChronoUnit.MICROS);
        if (!barbeiroId.equals(a.getBarbeiro().getId()) || !"AGENDADO".equals(a.getStatus())
                || "PENDENTE".equals(a.getComparecimento())
                || a.getDataHora().plusMinutes(a.getDuracaoMinutos()).isAfter(agora)
                || !esperadoEm.equals(a.getComparecimentoEm())) {
            throw new ConflitoNegocioException("Atendimento alterado ou indisponível. Atualize a agenda.");
        }
        if (decisao.equals(a.getComparecimento()) && resgate == a.isResgateFidelidade()) {
            throw new IllegalArgumentException("Selecione uma decisão diferente da atual.");
        }
        clienteService.bloquearParaFidelidade(a.getCliente().getId());
        long saldo = com.barbearia.agendamentos.dto.CartaoFidelidadeDTO.saldo(
                agendamentoRepository.findByClienteId(a.getCliente().getId()));
        long anterior = efeitoFidelidade(a.getComparecimento(), a.isResgateFidelidade());
        long novo = efeitoFidelidade(decisao, resgate);
        if (saldo - anterior + novo < 0) {
            throw new ConflitoNegocioException("A correção comprometeria um corte gratuito já resgatado. Revise os atendimentos envolvidos.");
        }
        // A inserção preserva os dados anteriores antes da alteração, na mesma transação.
        if (agendamentoRepository.auditarCorrecao(id, decisao, resgate, motivo.strip(), agora, usuario) != 1) {
            throw new ConflitoNegocioException("Não foi possível registrar a auditoria.");
        }
        a.setComparecimento(decisao);
        a.setResgateFidelidade(resgate);
        a.setComparecimentoEm(agora);
        a.setComparecimentoPor(usuario);
        return agendamentoRepository.save(a);
    }

    private static long efeitoFidelidade(String decisao, boolean resgate) {
        return "REALIZADO".equals(decisao) ? (resgate ? -com.barbearia.agendamentos.dto.CartaoFidelidadeDTO.CARIMBOS_POR_RECOMPENSA : 1) : 0;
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
