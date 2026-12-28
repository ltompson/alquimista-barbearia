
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
import com.barbearia.agendamentos.repository.AgendamentoRepository;
import com.barbearia.agendamentos.repository.BarbeiroRepository;
import com.barbearia.agendamentos.repository.BloqueioRepository;
import com.barbearia.agendamentos.repository.DiaDisponivelRepository;
import jakarta.persistence.LockModeType;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.transaction.annotation.Transactional;

import java.lang.reflect.Method;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class AgendamentoServiceTest {

    @Mock
    private AgendamentoRepository agendamentoRepository;

    @Mock
    private BloqueioRepository bloqueioRepository;

    @Mock
    private DiaDisponivelRepository diaDisponivelRepository;

    @Mock
    private BarbeiroService barbeiroService;

    @Mock
    private ServicoService servicoService;

    @Mock
    private ClienteService clienteService;

    @Mock
    private AdminService adminService;

    @InjectMocks
    private AgendamentoService agendamentoService;

    @Test
    void agendamentoDevePersistirDuracaoRealDoServico() {
        LocalDate data = LocalDate.now().plusDays(1);
        Barbeiro barbeiro = barbeiroAtivo(1L);
        Servico servico = servicoAtivo(2L, 45);
        Cliente cliente = cliente(3L);

        DiaDisponivel diaInteiro = new DiaDisponivel();
        diaInteiro.setData(data);
        diaInteiro.setBarbeiroId(barbeiro.getId());
        diaInteiro.setHorario(null);

        when(barbeiroService.buscarPorIdParaAgendamento(1L))
                .thenReturn(barbeiro);
        when(servicoService.buscarPorId(2L))
                .thenReturn(servico);
        when(clienteService.buscarPorId(3L))
                .thenReturn(cliente);
        when(diaDisponivelRepository.findByDataAndBarbeiroId(data, 1L))
                .thenReturn(List.of(diaInteiro));
        when(bloqueioRepository.findByDataAndBarbeiroId(data, 1L))
                .thenReturn(List.of());
        when(agendamentoRepository
                .findByBarbeiroIdAndDataHoraGreaterThanEqualAndDataHoraLessThanAndStatusNot(
                        any(), any(), any(), any()))
                .thenReturn(List.of());
        when(agendamentoRepository.save(any(Agendamento.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));

        Agendamento salvo = agendamentoService.agendar(
                cliente.getId(),
                barbeiro.getId(),
                servico.getId(),
                data.atTime(8, 0)
        );

        assertEquals(45, salvo.getServico().getDuracaoMinutos());
        assertEquals(45, salvo.getDuracaoMinutos());
        assertEquals(data.atTime(8, 0), salvo.getDataHora());

        verify(barbeiroService).buscarPorIdParaAgendamento(1L);
    }

    @Test
    void horariosDevemConsiderarSobreposicaoEPermitirOUltimoSlotCompativel() {
        LocalDate data = LocalDate.now().plusDays(1);
        Barbeiro barbeiro = barbeiroAtivo(1L);
        Servico servico = servicoAtivo(2L, 45);

        DiaDisponivel diaInteiro = new DiaDisponivel();
        diaInteiro.setData(data);
        diaInteiro.setBarbeiroId(barbeiro.getId());

        Servico servicoExistente = servicoAtivo(4L, 30);

        Agendamento existente = new Agendamento();
        existente.setServico(servicoExistente);
        existente.setDataHora(data.atTime(8, 30));
        existente.setDuracaoMinutos(30);

        when(barbeiroService.buscarPorId(1L))
                .thenReturn(barbeiro);
        when(servicoService.buscarPorId(2L))
                .thenReturn(servico);
        when(diaDisponivelRepository.findByDataAndBarbeiroId(data, 1L))
                .thenReturn(List.of(diaInteiro));
        when(agendamentoRepository
                .findByBarbeiroIdAndDataHoraGreaterThanEqualAndDataHoraLessThanAndStatusNot(
                        1L,
                        data.atStartOfDay(),
                        data.plusDays(1).atStartOfDay(),
                        "CANCELADO"))
                .thenReturn(List.of(existente));
        when(bloqueioRepository.findByDataAndBarbeiroId(data, 1L))
                .thenReturn(List.of());

        List<LocalTime> horarios =
                agendamentoService.getHorariosDisponiveis(data, 1L, 2L);

        assertFalse(horarios.contains(LocalTime.of(8, 0)));
        assertFalse(horarios.contains(LocalTime.of(8, 55)));
        assertTrue(horarios.contains(LocalTime.of(9, 30)));
        assertTrue(horarios.contains(LocalTime.of(17, 45)));
        assertFalse(horarios.contains(LocalTime.of(18, 15)));
        assertFalse(horarios.contains(LocalTime.of(18, 20)));
        assertFalse(horarios.contains(LocalTime.of(18, 30)));
    }

    @Test
    void deveUsarSnapshotDeTrintaMinutosMesmoQuandoServicoAtualTemSessenta() {
        LocalDate data = LocalDate.now().plusDays(1);

        List<LocalTime> horarios = horariosComReservaExistente(
                data,
                60,
                30
        );

        assertFalse(horarios.contains(LocalTime.of(8, 0)));
        assertTrue(horarios.contains(LocalTime.of(8, 45)));
    }

    @Test
    void deveUsarSnapshotDeSessentaMinutosMesmoQuandoServicoAtualTemTrinta() {
        LocalDate data = LocalDate.now().plusDays(1);

        List<LocalTime> horarios = horariosComReservaExistente(
                data,
                30,
                60
        );

        assertFalse(horarios.contains(LocalTime.of(8, 30)));
        assertTrue(horarios.contains(LocalTime.of(9, 30)));
    }

    @Test
    void snapshotNuloDeveSerTratadoConservadoramenteComoConflito() {
        LocalDate data = LocalDate.now().plusDays(1);

        List<LocalTime> horarios = horariosComReservaExistente(
                data,
                30,
                null
        );

        assertTrue(horarios.isEmpty());
    }

    @Test
    void snapshotZeroDeveSerTratadoConservadoramenteComoConflito() {
        LocalDate data = LocalDate.now().plusDays(1);

        List<LocalTime> horarios = horariosComReservaExistente(
                data,
                30,
                0
        );

        assertTrue(horarios.isEmpty());
    }

    @Test
    void diasBloqueadosIncluemDiaInteiroNovoELegadoMasNaoIntervaloParcial() {
        LocalDate dataCompleta = LocalDate.now().plusDays(2);
        LocalDate dataLegada = LocalDate.now().plusDays(3);
        LocalDate dataParcial = LocalDate.now().plusDays(4);

        Barbeiro barbeiro = barbeiroAtivo(1L);

        Bloqueio diaInteiro = new Bloqueio();
        diaInteiro.setData(dataCompleta);
        diaInteiro.setBarbeiroId(1L);
        diaInteiro.setHorario(LocalTime.of(8, 0));
        diaInteiro.setFimHorario(LocalTime.of(19, 0));
        diaInteiro.setModalidade(ModalidadeBloqueio.DIA_INTEIRO);

        Bloqueio legadoDiaInteiro = new Bloqueio();
        legadoDiaInteiro.setData(dataLegada);
        legadoDiaInteiro.setBarbeiroId(1L);
        legadoDiaInteiro.setHorario(null);

        Bloqueio intervaloParcial = new Bloqueio();
        intervaloParcial.setData(dataParcial);
        intervaloParcial.setBarbeiroId(1L);
        intervaloParcial.setHorario(LocalTime.of(10, 0));
        intervaloParcial.setFimHorario(LocalTime.of(10, 30));
        intervaloParcial.setModalidade(ModalidadeBloqueio.HORARIO);

        when(barbeiroService.buscarPorId(1L))
                .thenReturn(barbeiro);
        when(bloqueioRepository.findByBarbeiroIdAndDataGreaterThanEqual(
                1L, LocalDate.now()))
                .thenReturn(List.of(
                        diaInteiro,
                        legadoDiaInteiro,
                        intervaloParcial
                ));

        List<LocalDate> dias = agendamentoService.getDiasBloqueados(1L);

        assertTrue(dias.contains(dataCompleta));
        assertTrue(dias.contains(dataLegada));
        assertFalse(dias.contains(dataParcial));
    }

    @Test
    void funcionarioSoListaAgendamentosDoBarbeiroAssociado() {
        Admin funcionario = funcionarioAtivo(1L);

        List<Agendamento> agendamentosDoBarbeiro =
                List.of(new Agendamento());

        when(adminService.buscarPorUsuario("funcionario"))
                .thenReturn(funcionario);
        when(agendamentoRepository.findByBarbeiroId(1L))
                .thenReturn(agendamentosDoBarbeiro);

        assertEquals(
                agendamentosDoBarbeiro,
                agendamentoService.listarPermitidos("funcionario")
        );

        verify(agendamentoRepository).findByBarbeiroId(1L);
    }

    @Test
    void funcionarioNaoAcessaAgendamentosDeOutroBarbeiro() {
        Admin funcionario = funcionarioAtivo(1L);

        when(adminService.buscarPorUsuario("funcionario"))
                .thenReturn(funcionario);

        assertThrows(
                AccessDeniedException.class,
                () -> agendamentoService.validarAcessoAoBarbeiro(
                        "funcionario",
                        2L
                )
        );
    }

    @Test
    void contaInativaNaoPodeAcessarAgendamentos() {
        Admin funcionario = funcionarioAtivo(1L);
        funcionario.setAtivo(false);

        when(adminService.buscarPorUsuario("funcionario"))
                .thenReturn(funcionario);

        assertThrows(
                AccessDeniedException.class,
                () -> agendamentoService.validarAcessoAoBarbeiro(
                        "funcionario",
                        1L
                )
        );
    }

    @Test
    void reservaUsaTransacaoEConsultaComBloqueioPessimista() throws Exception {
        Method agendar = AgendamentoService.class.getMethod(
                "agendar",
                Long.class,
                Long.class,
                Long.class,
                LocalDateTime.class
        );

        Method cancelar = AgendamentoService.class.getMethod(
                "cancelar",
                Long.class,
                String.class
        );

        Method reagendar = AgendamentoService.class.getMethod(
                "reagendar",
                Long.class,
                Long.class,
                Long.class,
                LocalDateTime.class,
                String.class
        );

        Method buscarComLock = BarbeiroRepository.class.getMethod(
                "findByIdForUpdate",
                Long.class
        );

        assertTrue(agendar.isAnnotationPresent(Transactional.class));
        assertTrue(cancelar.isAnnotationPresent(Transactional.class));
        assertTrue(reagendar.isAnnotationPresent(Transactional.class));

        assertEquals(
                LockModeType.PESSIMISTIC_WRITE,
                buscarComLock.getAnnotation(Lock.class).value()
        );
    }

    @Test
    void cancelamentoBuscaBarbeiroAdquireLockELeStatusDepoisDoLock() {
        Barbeiro barbeiro = barbeiroAtivo(1L);
        Admin admin = adminAtivo();

        Agendamento reserva = agendamento(9L, barbeiro, "AGENDADO");

        when(adminService.buscarPorUsuario("admin"))
                .thenReturn(admin);
        when(agendamentoRepository.findBarbeiroIdByAgendamentoId(9L))
                .thenReturn(Optional.of(1L));
        when(barbeiroService.buscarPorIdParaAgendamento(1L))
                .thenReturn(barbeiro);
        when(agendamentoRepository.findById(9L))
                .thenReturn(Optional.of(reserva));
        when(agendamentoRepository.save(reserva))
                .thenReturn(reserva);

        Agendamento cancelado =
                agendamentoService.cancelar(9L, "admin");

        assertEquals("CANCELADO", cancelado.getStatus());

        var ordem = inOrder(agendamentoRepository, barbeiroService);

        ordem.verify(agendamentoRepository)
                .findBarbeiroIdByAgendamentoId(9L);
        ordem.verify(barbeiroService)
                .buscarPorIdParaAgendamento(1L);
        ordem.verify(agendamentoRepository)
                .findById(9L);
        ordem.verify(agendamentoRepository)
                .save(reserva);
    }

    @Test
    void funcionarioPodeCancelarAgendamentoDoProprioBarbeiro() {
        Barbeiro barbeiro = barbeiroAtivo(1L);
        Admin funcionario = funcionarioAtivo(1L);

        Agendamento reserva = agendamento(9L, barbeiro, "AGENDADO");

        when(adminService.buscarPorUsuario("funcionario"))
                .thenReturn(funcionario);
        when(agendamentoRepository.findBarbeiroIdByAgendamentoId(9L))
                .thenReturn(Optional.of(1L));
        when(barbeiroService.buscarPorIdParaAgendamento(1L))
                .thenReturn(barbeiro);
        when(agendamentoRepository.findById(9L))
                .thenReturn(Optional.of(reserva));
        when(agendamentoRepository.save(reserva))
                .thenReturn(reserva);

        Agendamento cancelado =
                agendamentoService.cancelar(9L, "funcionario");

        assertEquals("CANCELADO", cancelado.getStatus());
        verify(agendamentoRepository).save(reserva);
    }

    @Test
    void funcionarioNaoPodeCancelarAgendamentoDeOutroBarbeiro() {
        Barbeiro barbeiro = barbeiroAtivo(2L);
        Admin funcionario = funcionarioAtivo(1L);

        Agendamento reserva = agendamento(9L, barbeiro, "AGENDADO");

        when(adminService.buscarPorUsuario("funcionario"))
                .thenReturn(funcionario);
        when(agendamentoRepository.findBarbeiroIdByAgendamentoId(9L))
                .thenReturn(Optional.of(2L));
        when(barbeiroService.buscarPorIdParaAgendamento(2L))
                .thenReturn(barbeiro);
        when(agendamentoRepository.findById(9L))
                .thenReturn(Optional.of(reserva));

        assertThrows(
                AccessDeniedException.class,
                () -> agendamentoService.cancelar(9L, "funcionario")
        );

        verify(agendamentoRepository, never())
                .save(any(Agendamento.class));
    }

    @Test
    void naoDeveCancelarAgendamentoJaCancelado() {
        Barbeiro barbeiro = barbeiroAtivo(1L);
        Admin admin = adminAtivo();

        Agendamento reserva = agendamento(9L, barbeiro, "CANCELADO");

        when(adminService.buscarPorUsuario("admin"))
                .thenReturn(admin);
        when(agendamentoRepository.findBarbeiroIdByAgendamentoId(9L))
                .thenReturn(Optional.of(1L));
        when(barbeiroService.buscarPorIdParaAgendamento(1L))
                .thenReturn(barbeiro);
        when(agendamentoRepository.findById(9L))
                .thenReturn(Optional.of(reserva));

        assertThrows(
                ConflitoNegocioException.class,
                () -> agendamentoService.cancelar(9L, "admin")
        );

        verify(agendamentoRepository, never())
                .save(any(Agendamento.class));
    }

    @Test
    void funcionarioNaoPodeReagendarParaOutroBarbeiro() {
        Barbeiro barbeiroOriginal = barbeiroAtivo(1L);
        Barbeiro barbeiroDestino = barbeiroAtivo(2L);
        Admin funcionario = funcionarioAtivo(1L);

        Agendamento reserva = agendamento(
                9L,
                barbeiroOriginal,
                "AGENDADO"
        );

        when(adminService.buscarPorUsuario("funcionario"))
                .thenReturn(funcionario);
        when(agendamentoRepository.findBarbeiroIdByAgendamentoId(9L))
                .thenReturn(Optional.of(1L));
        when(barbeiroService.buscarPorIdParaAgendamento(1L))
                .thenReturn(barbeiroOriginal);
        when(barbeiroService.buscarPorIdParaAgendamento(2L))
                .thenReturn(barbeiroDestino);
        when(agendamentoRepository.findById(9L))
                .thenReturn(Optional.of(reserva));

        assertThrows(
                AccessDeniedException.class,
                () -> agendamentoService.reagendar(
                        9L,
                        2L,
                        3L,
                        LocalDate.now().plusDays(1).atTime(10, 0),
                        "funcionario"
                )
        );

        verify(agendamentoRepository, never())
                .save(any(Agendamento.class));
    }

    @Test
    void naoDeveReagendarAgendamentoJaCancelado() {
        Barbeiro barbeiro = barbeiroAtivo(1L);
        Admin admin = adminAtivo();

        Agendamento reserva = agendamento(
                9L,
                barbeiro,
                "CANCELADO"
        );

        when(adminService.buscarPorUsuario("admin"))
                .thenReturn(admin);
        when(agendamentoRepository.findBarbeiroIdByAgendamentoId(9L))
                .thenReturn(Optional.of(1L));
        when(barbeiroService.buscarPorIdParaAgendamento(1L))
                .thenReturn(barbeiro);
        when(agendamentoRepository.findById(9L))
                .thenReturn(Optional.of(reserva));

        assertThrows(
                ConflitoNegocioException.class,
                () -> agendamentoService.reagendar(
                        9L,
                        1L,
                        2L,
                        LocalDate.now().plusDays(1).atTime(10, 0),
                        "admin"
                )
        );

        verify(agendamentoRepository, never())
                .save(any(Agendamento.class));
    }

    @Test
    void expedienteSemanalAutomaticoSemLiberacoesPorData() {
        LocalDate segunda = LocalDate.now().with(java.time.temporal.TemporalAdjusters.next(java.time.DayOfWeek.MONDAY));
        when(barbeiroService.buscarPorId(1L)).thenReturn(barbeiroAtivo(1L));
        when(servicoService.buscarPorId(2L)).thenReturn(servicoAtivo(2L, 45));

        List<LocalTime> segundaSlots = agendamentoService.getHorariosDisponiveis(segunda, 1L, 2L);
        assertEquals(10, segundaSlots.size());
        assertEquals(LocalTime.of(9, 0), segundaSlots.get(0));
        assertTrue(segundaSlots.contains(LocalTime.of(11, 15)));
        assertFalse(segundaSlots.contains(LocalTime.of(11, 30)));
        assertTrue(segundaSlots.contains(LocalTime.of(9, 45)));
        assertFalse(segundaSlots.contains(LocalTime.of(10, 5)));
        assertFalse(segundaSlots.contains(LocalTime.of(11, 20)));
        assertFalse(segundaSlots.contains(LocalTime.of(12, 0)));
        assertFalse(segundaSlots.contains(LocalTime.of(13, 30)));
        assertTrue(segundaSlots.contains(LocalTime.of(14, 0)));
        assertEquals(LocalTime.of(17, 45), segundaSlots.get(segundaSlots.size() - 1));

        List<LocalTime> terca = agendamentoService.getHorariosDisponiveis(segunda.plusDays(1), 1L, 2L);
        assertEquals(6, terca.size());
        assertEquals(LocalTime.of(14, 0), terca.get(0));
        assertEquals(segundaSlots, agendamentoService.getHorariosDisponiveis(segunda.plusDays(2), 1L, 2L));
        assertEquals(segundaSlots, agendamentoService.getHorariosDisponiveis(segunda.plusDays(3), 1L, 2L));
        assertEquals(segundaSlots, agendamentoService.getHorariosDisponiveis(segunda.plusDays(4), 1L, 2L));
        List<LocalTime> sabado = agendamentoService.getHorariosDisponiveis(segunda.plusDays(5), 1L, 2L);
        assertEquals(12, sabado.size());
        assertEquals(LocalTime.of(9, 0), sabado.get(0));
        assertEquals(LocalTime.of(17, 15), sabado.get(sabado.size() - 1));
        assertTrue(agendamentoService.getHorariosDisponiveis(segunda.plusDays(6), 1L, 2L).isEmpty());
    }

    @Test
    void reservaNoIntervaloSemLiberacaoExcepcionalDeveSerRecusada() {
        LocalDate segunda = LocalDate.now().with(java.time.temporal.TemporalAdjusters.next(java.time.DayOfWeek.MONDAY));
        when(barbeiroService.buscarPorIdParaAgendamento(1L)).thenReturn(barbeiroAtivo(1L));
        when(servicoService.buscarPorId(2L)).thenReturn(servicoAtivo(2L, 30));
        when(clienteService.buscarPorId(3L)).thenReturn(cliente(3L));
        assertThrows(IllegalArgumentException.class,
                () -> agendamentoService.agendar(3L, 1L, 2L, segunda.atTime(12, 30)));
        verify(agendamentoRepository, never()).save(any(Agendamento.class));
    }

    @Test
    void reservaNoExpedientePadraoNaoExigeLiberacaoManual() {
        LocalDate segunda = LocalDate.now().with(java.time.temporal.TemporalAdjusters.next(java.time.DayOfWeek.MONDAY));
        when(barbeiroService.buscarPorIdParaAgendamento(1L)).thenReturn(barbeiroAtivo(1L));
        when(servicoService.buscarPorId(2L)).thenReturn(servicoAtivo(2L, 45));
        when(clienteService.buscarPorId(3L)).thenReturn(cliente(3L));
        when(agendamentoRepository.save(any(Agendamento.class))).thenAnswer(invocation -> invocation.getArgument(0));
        Agendamento salvo = agendamentoService.agendar(3L, 1L, 2L, segunda.atTime(11, 15));
        assertEquals(45, salvo.getDuracaoMinutos());
        assertEquals(segunda.atTime(11, 15), salvo.getDataHora());
    }

    @Test
    void liberacaoExcepcionalDeDomingoRespeitaBloqueios() {
        LocalDate domingo = LocalDate.now().with(java.time.temporal.TemporalAdjusters.next(java.time.DayOfWeek.SUNDAY));
        when(barbeiroService.buscarPorId(1L)).thenReturn(barbeiroAtivo(1L));
        when(servicoService.buscarPorId(2L)).thenReturn(servicoAtivo(2L, 30));
        DiaDisponivel dia = new DiaDisponivel();
        dia.setData(domingo);
        dia.setBarbeiroId(1L);
        dia.setHorario(LocalTime.of(10, 0));
        when(diaDisponivelRepository.findByDataAndBarbeiroId(domingo, 1L)).thenReturn(List.of(dia));
        assertEquals(List.of(LocalTime.of(10, 0)), agendamentoService.getHorariosDisponiveis(domingo, 1L, 2L));
        Bloqueio bloqueio = new Bloqueio();
        bloqueio.setData(domingo);
        bloqueio.setHorario(LocalTime.of(10, 0));
        bloqueio.setFimHorario(LocalTime.of(10, 30));
        when(bloqueioRepository.findByDataAndBarbeiroId(domingo, 1L)).thenReturn(List.of(bloqueio));
        assertTrue(agendamentoService.getHorariosDisponiveis(domingo, 1L, 2L).isEmpty());
    }

    @Test
    void calendarioMensalDistingueDuracaoEIndisponibilidade() {
        LocalDate segunda = LocalDate.now().with(java.time.temporal.TemporalAdjusters.next(java.time.DayOfWeek.MONDAY));
        LocalDate terca = segunda.plusDays(1);
        when(barbeiroService.buscarPorId(1L)).thenReturn(barbeiroAtivo(1L));
        when(servicoService.buscarPorId(2L)).thenReturn(servicoAtivo(2L, 45));
        Bloqueio bloqueio = new Bloqueio();
        bloqueio.setData(terca);
        bloqueio.setHorario(null);
        when(bloqueioRepository.findByBarbeiroIdAndDataBetween(1L, segunda, terca))
                .thenReturn(List.of(bloqueio));
        assertEquals(List.of(terca), agendamentoService.getDiasSemHorarios(segunda, terca, 1L, 2L));
        assertThrows(IllegalArgumentException.class,
                () -> agendamentoService.getDiasSemHorarios(segunda, segunda.plusDays(31), 1L, 2L));
    }

    private List<LocalTime> horariosComReservaExistente(
            LocalDate data,
            int duracaoServicoAtual,
            Integer duracaoSnapshot
    ) {
        Barbeiro barbeiro = barbeiroAtivo(1L);
        Servico servicoAtual = servicoAtivo(2L, duracaoServicoAtual);

        DiaDisponivel diaInteiro = new DiaDisponivel();
        diaInteiro.setData(data);
        diaInteiro.setBarbeiroId(1L);
        diaInteiro.setHorario(null);

        Agendamento existente = new Agendamento();
        existente.setServico(servicoAtivo(4L, duracaoServicoAtual));
        existente.setDataHora(data.atTime(8, 0));
        existente.setDuracaoMinutos(duracaoSnapshot);

        when(barbeiroService.buscarPorId(1L))
                .thenReturn(barbeiro);
        when(servicoService.buscarPorId(2L))
                .thenReturn(servicoAtual);
        when(diaDisponivelRepository.findByDataAndBarbeiroId(data, 1L))
                .thenReturn(List.of(diaInteiro));
        when(agendamentoRepository
                .findByBarbeiroIdAndDataHoraGreaterThanEqualAndDataHoraLessThanAndStatusNot(
                        1L,
                        data.atStartOfDay(),
                        data.plusDays(1).atStartOfDay(),
                        "CANCELADO"))
                .thenReturn(List.of(existente));
        when(bloqueioRepository.findByDataAndBarbeiroId(data, 1L))
                .thenReturn(List.of());

        return agendamentoService.getHorariosDisponiveis(data, 1L, 2L);
    }

    @Test
    void comparecimentoConfirmadoUmaVezSemDuplicarCredito() {
        var a = agendamento(10L, barbeiroAtivo(1L), "AGENDADO");
        a.setCliente(cliente(3L)); a.setDataHora(LocalDateTime.now().minusDays(2));
        when(agendamentoRepository.findBarbeiroIdByAgendamentoId(10L)).thenReturn(Optional.of(1L));
        when(barbeiroService.buscarPorIdParaAgendamento(1L)).thenReturn(a.getBarbeiro());
        when(agendamentoRepository.findById(10L)).thenReturn(Optional.of(a));
        when(adminService.buscarPorUsuario("barbeiro")).thenReturn(funcionarioAtivo(1L));
        when(agendamentoRepository.save(a)).thenReturn(a);
        assertEquals("REALIZADO", agendamentoService.registrarComparecimento(10L, "REALIZADO", false, "barbeiro").getComparecimento());
        assertEquals("REALIZADO", agendamentoService.registrarComparecimento(10L, "REALIZADO", false, "barbeiro").getComparecimento());
        assertThrows(ConflitoNegocioException.class, () -> agendamentoService.registrarComparecimento(10L, "NAO_REALIZADO", false, "barbeiro"));
        verify(agendamentoRepository).save(a);
        verify(clienteService).bloquearParaFidelidade(3L);
    }

    @Test
    void funcionarioNaoConfirmaReservaDeOutroBarbeiro() {
        var a = agendamento(10L, barbeiroAtivo(2L), "AGENDADO");
        a.setCliente(cliente(3L)); a.setDataHora(LocalDateTime.now().minusDays(2));
        when(agendamentoRepository.findBarbeiroIdByAgendamentoId(10L)).thenReturn(Optional.of(2L));
        when(barbeiroService.buscarPorIdParaAgendamento(2L)).thenReturn(a.getBarbeiro());
        when(agendamentoRepository.findById(10L)).thenReturn(Optional.of(a));
        when(adminService.buscarPorUsuario("barbeiro")).thenReturn(funcionarioAtivo(1L));
        assertThrows(AccessDeniedException.class, () -> agendamentoService.registrarComparecimento(10L, "REALIZADO", false, "barbeiro"));
        verify(agendamentoRepository, never()).save(any(Agendamento.class));
    }

    @Test
    void naoPermiteConfirmarHorarioFuturoNemResgateSemSaldo() {
        var a = agendamento(10L, barbeiroAtivo(1L), "AGENDADO");
        a.setCliente(cliente(3L)); a.setDataHora(LocalDateTime.now().plusDays(2));
        when(agendamentoRepository.findBarbeiroIdByAgendamentoId(10L)).thenReturn(Optional.of(1L));
        when(barbeiroService.buscarPorIdParaAgendamento(1L)).thenReturn(a.getBarbeiro());
        when(agendamentoRepository.findById(10L)).thenReturn(Optional.of(a));
        when(adminService.buscarPorUsuario("barbeiro")).thenReturn(funcionarioAtivo(1L));
        assertThrows(ConflitoNegocioException.class, () -> agendamentoService.registrarComparecimento(10L, "REALIZADO", false, "barbeiro"));
        a.setDataHora(LocalDateTime.now().minusDays(2));
        when(agendamentoRepository.findByClienteId(3L)).thenReturn(List.of(a));
        assertThrows(ConflitoNegocioException.class, () -> agendamentoService.registrarComparecimento(10L, "REALIZADO", true, "barbeiro"));
        assertEquals("PENDENTE", a.getComparecimento());
        verify(agendamentoRepository, never()).save(any(Agendamento.class));
    }

    @Test
    void correcaoAdministrativaAuditaAntesDeAlterarERecusaVersaoAntiga() {
        var a = agendamento(10L, barbeiroAtivo(1L), "AGENDADO");
        a.setCliente(cliente(3L)); a.setDataHora(LocalDateTime.now().minusDays(2));
        var anterior = LocalDateTime.now().minusDays(1);
        a.setComparecimento("REALIZADO"); a.setComparecimentoEm(anterior); a.setComparecimentoPor("barbeiro");
        when(agendamentoRepository.findBarbeiroIdByAgendamentoId(10L)).thenReturn(Optional.of(1L));
        when(barbeiroService.buscarPorIdParaAgendamento(1L)).thenReturn(a.getBarbeiro());
        when(agendamentoRepository.findById(10L)).thenReturn(Optional.of(a));
        when(adminService.buscarPorUsuario("admin")).thenReturn(adminAtivo());
        when(agendamentoRepository.findByClienteId(3L)).thenReturn(List.of(a));
        when(agendamentoRepository.auditarCorrecao(any(), any(), org.mockito.ArgumentMatchers.anyBoolean(), any(), any(), any()))
                .thenAnswer(i -> { assertEquals("REALIZADO", a.getComparecimento()); return 1; });
        when(agendamentoRepository.save(a)).thenReturn(a);
        assertEquals("NAO_REALIZADO", agendamentoService.corrigirComparecimento(10L, "NAO_REALIZADO", false,
                anterior, "Confirmação equivocada", "admin").getComparecimento());
        assertEquals("admin", a.getComparecimentoPor());
        assertThrows(ConflitoNegocioException.class, () -> agendamentoService.corrigirComparecimento(10L, "REALIZADO", false,
                anterior, "Tentativa desatualizada", "admin"));
        verify(agendamentoRepository).save(a);
    }

    @Test
    void correcaoNaoPermiteFuncionarioNemSaldoNegativo() {
        var a = agendamento(10L, barbeiroAtivo(1L), "AGENDADO");
        a.setCliente(cliente(3L)); a.setDataHora(LocalDateTime.now().minusDays(2));
        var anterior = LocalDateTime.now().minusDays(1);
        a.setComparecimento("REALIZADO"); a.setComparecimentoEm(anterior);
        when(adminService.buscarPorUsuario("barbeiro")).thenReturn(funcionarioAtivo(1L));
        assertThrows(AccessDeniedException.class, () -> agendamentoService.corrigirComparecimento(10L, "NAO_REALIZADO", false,
                anterior, "Confirmação equivocada", "barbeiro"));
        when(adminService.buscarPorUsuario("admin")).thenReturn(adminAtivo());
        when(agendamentoRepository.findBarbeiroIdByAgendamentoId(10L)).thenReturn(Optional.of(1L));
        when(barbeiroService.buscarPorIdParaAgendamento(1L)).thenReturn(a.getBarbeiro());
        when(agendamentoRepository.findById(10L)).thenReturn(Optional.of(a));
        when(agendamentoRepository.findByClienteId(3L)).thenReturn(List.of(a));
        assertThrows(ConflitoNegocioException.class, () -> agendamentoService.corrigirComparecimento(10L, "REALIZADO", true,
                anterior, "Resgate não disponível", "admin"));
        verify(agendamentoRepository, never()).auditarCorrecao(any(), any(),
                org.mockito.ArgumentMatchers.anyBoolean(), any(), any(), any());
        verify(agendamentoRepository, never()).save(any(Agendamento.class));
    }

    private Barbeiro barbeiroAtivo(Long id) {
        Barbeiro barbeiro = new Barbeiro();
        barbeiro.setId(id);
        barbeiro.setAtivo(true);
        return barbeiro;
    }

    private Servico servicoAtivo(Long id, int duracao) {
        Servico servico = new Servico();
        servico.setId(id);
        servico.setAtivo(true);
        servico.setDuracaoMinutos(duracao);
        return servico;
    }

    private Cliente cliente(Long id) {
        Cliente cliente = new Cliente();
        cliente.setId(id);
        return cliente;
    }

    private Admin adminAtivo() {
        Admin admin = new Admin();
        admin.setRole("ADMIN");
        admin.setAtivo(true);
        return admin;
    }

    private Admin funcionarioAtivo(Long barbeiroId) {
        Admin funcionario = new Admin();
        funcionario.setRole("FUNCIONARIO");
        funcionario.setAtivo(true);
        funcionario.setBarbeiroId(barbeiroId);
        return funcionario;
    }

    private Agendamento agendamento(
            Long id,
            Barbeiro barbeiro,
            String status
    ) {
        Agendamento reserva = new Agendamento();
        reserva.setId(id);
        reserva.setBarbeiro(barbeiro);
        reserva.setStatus(status);
        reserva.setDuracaoMinutos(30);
        return reserva;
    }
}
