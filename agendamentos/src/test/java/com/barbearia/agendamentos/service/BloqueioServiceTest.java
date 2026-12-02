
package com.barbearia.agendamentos.service;

import com.barbearia.agendamentos.dto.BloqueioRequestDTO;
import com.barbearia.agendamentos.entity.Agendamento;
import com.barbearia.agendamentos.entity.Barbeiro;
import com.barbearia.agendamentos.entity.Bloqueio;
import com.barbearia.agendamentos.entity.BloqueioAgendamentoAfetado;
import com.barbearia.agendamentos.entity.ModalidadeBloqueio;
import com.barbearia.agendamentos.entity.Servico;
import com.barbearia.agendamentos.exception.ConflitoNegocioException;
import com.barbearia.agendamentos.repository.AgendamentoRepository;
import com.barbearia.agendamentos.repository.BarbeiroRepository;
import com.barbearia.agendamentos.repository.BloqueioAgendamentoAfetadoRepository;
import com.barbearia.agendamentos.repository.BloqueioRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class BloqueioServiceTest {

    private static final LocalDate DATA = LocalDate.of(2031, 5, 12);

    @Mock
    private BloqueioRepository repository;

    @Mock
    private BarbeiroRepository barbeiroRepository;

    @Mock
    private AgendamentoRepository agendamentoRepository;

    @Mock
    private BloqueioAgendamentoAfetadoRepository afetadosRepository;

    @InjectMocks
    private BloqueioService service;

    private Barbeiro barbeiroA;
    private Barbeiro barbeiroB;

    @BeforeEach
    void prepararBarbeiros() {
        barbeiroA = barbeiro(1L);
        barbeiroB = barbeiro(2L);

        lenient().when(barbeiroRepository.findByIdForUpdate(1L))
                .thenReturn(Optional.of(barbeiroA));

        lenient().when(barbeiroRepository.findByIdForUpdate(2L))
                .thenReturn(Optional.of(barbeiroB));

        lenient().when(agendamentoRepository
                .findByBarbeiroIdAndDataHoraGreaterThanEqualAndDataHoraLessThanAndStatusNot(
                        any(), any(), any(), any()))
                .thenReturn(List.of());

        lenient().when(afetadosRepository.findByBloqueioId(any()))
                .thenReturn(List.of());

        lenient().when(repository.saveAndFlush(any(Bloqueio.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));
    }

    @Test
    void previaECriacaoRecusamDuplicadosESobreposicoesParciais() {
        when(repository.findByDataAndBarbeiroId(DATA, 1L))
                .thenReturn(List.of(intervalo(1L, 10, 0, 11, 0)));

        BloqueioRequestDTO duplicado = horario(1L, 10, 0, 11, 0);
        BloqueioRequestDTO parcial = horario(1L, 10, 30, 11, 30);

        assertThrows(ConflitoNegocioException.class,
                () -> service.visualizarAfetados(duplicado));
        assertThrows(ConflitoNegocioException.class,
                () -> service.criar(duplicado));
        assertThrows(ConflitoNegocioException.class,
                () -> service.visualizarAfetados(parcial));
        assertThrows(ConflitoNegocioException.class,
                () -> service.criar(parcial));

        verify(repository, never()).saveAndFlush(any(Bloqueio.class));
    }

    @Test
    void permiteFimInclusivoDoProximoIntervaloEBarbeiroDiferente() {
        when(repository.findByDataAndBarbeiroId(DATA, 1L))
                .thenReturn(List.of(intervalo(1L, 10, 0, 11, 0)));

        when(repository.findByDataAndBarbeiroId(DATA, 2L))
                .thenReturn(List.of());

        service.criar(horario(1L, 11, 0, 11, 30));
        service.criar(horario(2L, 10, 0, 11, 0));

        verify(repository, times(2)).saveAndFlush(any(Bloqueio.class));
    }

    @Test
    void turnoEDiaInteiroUsamSeusLimitesEfetivos() {
        when(repository.findByDataAndBarbeiroId(DATA, 1L))
                .thenReturn(List.of(intervalo(1L, 11, 0, 12, 0)));

        BloqueioRequestDTO manha = new BloqueioRequestDTO(DATA, 1L,
                ModalidadeBloqueio.TURNO, null, null, "MANHA", null);

        BloqueioRequestDTO diaInteiro = new BloqueioRequestDTO(DATA, 1L,
                ModalidadeBloqueio.DIA_INTEIRO, null, null, null, null);

        BloqueioRequestDTO tardeAdjacente = new BloqueioRequestDTO(DATA, 1L,
                ModalidadeBloqueio.TURNO, null, null, "TARDE", null);

        assertThrows(ConflitoNegocioException.class,
                () -> service.criar(manha));
        assertThrows(ConflitoNegocioException.class,
                () -> service.criar(diaInteiro));

        service.criar(tardeAdjacente);
    }

    @Test
    void bloqueioLegadoDiaInteiroEReconhecidoEBarbeiroNuloNaoViraGlobal() {
        Bloqueio legadoDiaInteiro = new Bloqueio();
        legadoDiaInteiro.setData(DATA);
        legadoDiaInteiro.setBarbeiroId(1L);
        legadoDiaInteiro.setHorario(null);

        when(repository.findByDataAndBarbeiroId(DATA, 1L))
                .thenReturn(List.of(legadoDiaInteiro));

        when(repository.findByDataAndBarbeiroId(DATA, 2L))
                .thenReturn(List.of());

        assertThrows(ConflitoNegocioException.class,
                () -> service.criar(horario(1L, 8, 0, 8, 30)));

        service.criar(horario(2L, 8, 0, 8, 30));
    }

    @Test
    void usaSnapshotDeTrintaMinutosMesmoQuandoServicoAtualDuraSessenta() {
        Agendamento agendamento = agendamento(30, 60);

        when(agendamentoRepository
                .findByBarbeiroIdAndDataHoraGreaterThanEqualAndDataHoraLessThanAndStatusNot(
                        1L, DATA.atStartOfDay(), DATA.plusDays(1).atStartOfDay(), "CANCELADO"))
                .thenReturn(List.of(agendamento));

        service.criar(horario(1L, 10, 30, 11, 0));

        verify(afetadosRepository, never()).save(any(BloqueioAgendamentoAfetado.class));
    }

    @Test
    void usaSnapshotDeSessentaMinutosMesmoQuandoServicoAtualDuraTrinta() {
        Agendamento agendamento = agendamento(60, 30);

        when(agendamentoRepository
                .findByBarbeiroIdAndDataHoraGreaterThanEqualAndDataHoraLessThanAndStatusNot(
                        1L, DATA.atStartOfDay(), DATA.plusDays(1).atStartOfDay(), "CANCELADO"))
                .thenReturn(List.of(agendamento));

        service.criar(horario(1L, 10, 30, 11, 0));

        ArgumentCaptor<BloqueioAgendamentoAfetado> captor =
                ArgumentCaptor.forClass(BloqueioAgendamentoAfetado.class);

        verify(afetadosRepository).save(captor.capture());

        assertSame(agendamento, captor.getValue().getAgendamento());
    }

    @Test
    void incluiAgendamentosComSnapshotNuloOuZeroComoAfetados() {
        Agendamento snapshotNulo = agendamento(null, 30);
        Agendamento snapshotZero = agendamento(0, 30);

        when(agendamentoRepository
                .findByBarbeiroIdAndDataHoraGreaterThanEqualAndDataHoraLessThanAndStatusNot(
                        1L, DATA.atStartOfDay(), DATA.plusDays(1).atStartOfDay(), "CANCELADO"))
                .thenReturn(List.of(snapshotNulo, snapshotZero));

        service.criar(horario(1L, 10, 30, 11, 0));

        ArgumentCaptor<BloqueioAgendamentoAfetado> captor =
                ArgumentCaptor.forClass(BloqueioAgendamentoAfetado.class);

        verify(afetadosRepository, times(2)).save(captor.capture());

        List<BloqueioAgendamentoAfetado> vinculos = captor.getAllValues();

        assertEquals(2, vinculos.size());
        assertSame(snapshotNulo, vinculos.get(0).getAgendamento());
        assertSame(snapshotZero, vinculos.get(1).getAgendamento());
    }

    private Agendamento agendamento(Integer duracaoSnapshot, int duracaoServicoAtual) {
        Servico servico = new Servico();
        servico.setId(1L);
        servico.setNome("Corte");
        servico.setDuracaoMinutos(duracaoServicoAtual);

        Agendamento agendamento = new Agendamento();
        agendamento.setId(1L);
        agendamento.setServico(servico);
        agendamento.setDataHora(DATA.atTime(10, 0));
        agendamento.setDuracaoMinutos(duracaoSnapshot);
        agendamento.setStatus("AGENDADO");

        return agendamento;
    }

    private BloqueioRequestDTO horario(Long barbeiroId, int inicioHora, int inicioMinuto,
                                       int fimHora, int fimMinuto) {
        return new BloqueioRequestDTO(DATA, barbeiroId, ModalidadeBloqueio.HORARIO,
                LocalTime.of(inicioHora, inicioMinuto),
                LocalTime.of(fimHora, fimMinuto), null, null);
    }

    private Bloqueio intervalo(Long barbeiroId, int inicioHora, int inicioMinuto,
                               int fimHora, int fimMinuto) {
        Bloqueio bloqueio = new Bloqueio();
        bloqueio.setData(DATA);
        bloqueio.setBarbeiroId(barbeiroId);
        bloqueio.setHorario(LocalTime.of(inicioHora, inicioMinuto));
        bloqueio.setFimHorario(LocalTime.of(fimHora, fimMinuto));
        bloqueio.setModalidade(ModalidadeBloqueio.HORARIO);
        return bloqueio;
    }

    private Barbeiro barbeiro(Long id) {
        Barbeiro barbeiro = new Barbeiro();
        barbeiro.setId(id);
        return barbeiro;
    }
}
