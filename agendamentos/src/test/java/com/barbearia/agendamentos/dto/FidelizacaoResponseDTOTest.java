package com.barbearia.agendamentos.dto;

import com.barbearia.agendamentos.entity.Agendamento;
import com.barbearia.agendamentos.entity.Barbeiro;
import com.barbearia.agendamentos.entity.Cliente;
import org.junit.jupiter.api.Test;
import java.time.LocalDate;
import java.util.List;
import static org.junit.jupiter.api.Assertions.*;

class FidelizacaoResponseDTOTest {
    private Agendamento reserva(long id, long clienteId, long barbeiroId, String dia, Integer dias, String status) {
        var cliente = new Cliente();
        cliente.setId(clienteId); cliente.setNome("Mesmo nome"); cliente.setTelefone("86999990000");
        var barbeiro = new Barbeiro();
        barbeiro.setId(barbeiroId); barbeiro.setNome("Profissional " + barbeiroId);
        var a = new Agendamento();
        a.setId(id); a.setCliente(cliente); a.setBarbeiro(barbeiro);
        a.setDataHora(LocalDate.parse(dia).atTime(9,0)); a.setFrequenciaRetornoDias(dias); a.setStatus(status);
        return a;
    }

    @Test
    void agrupaPorParInternoEUsaUltimaReservaValida() {
        var antiga = reserva(1,1,1,"2026-12-01",15,"AGENDADO");
        var nova = reserva(2,1,1,"2026-12-12",20,"AGENDADO");
        var outroBarbeiro = reserva(3,1,2,"2026-12-01",30,"AGENDADO");
        var outroCliente = reserva(4,2,1,"2026-12-01",15,"AGENDADO");
        var ciclos = FidelizacaoResponseDTO.deAgendamentos(List.of(nova, antiga, outroBarbeiro, outroCliente));
        assertEquals(List.of(4L,3L,2L), ciclos.stream().map(FidelizacaoResponseDTO::id).toList());
        assertEquals(LocalDate.parse("2027-01-01"), ciclos.get(2).proximoLembrete());
        assertEquals(15, antiga.getFrequenciaRetornoDias());
        assertEquals(20, nova.getFrequenciaRetornoDias());
    }

    @Test
    void semAdesaoEncerraCicloECancelamentoPermiteReavaliarAnterior() {
        var antiga = reserva(1,1,1,"2026-12-01",15,"AGENDADO");
        var nova = reserva(2,1,1,"2026-12-12",null,"AGENDADO");
        var semFrequencia = FidelizacaoResponseDTO.deAgendamentos(List.of(antiga,nova), LocalDate.parse("2026-12-08")).get(0);
        assertEquals(2L, semFrequencia.id());
        assertNull(semFrequencia.frequenciaRetornoDias());
        assertNull(semFrequencia.proximoLembrete());
        assertEquals(LocalDate.parse("2026-12-01"), semFrequencia.ultimoAgendamentoDecorrido());
        assertEquals(LocalDate.parse("2026-12-12"), semFrequencia.ultimoAgendamento());
        nova.setStatus("CANCELADO");
        var ciclo = FidelizacaoResponseDTO.deAgendamentos(List.of(antiga,nova)).get(0);
        assertEquals(1L,ciclo.id());
        assertEquals(LocalDate.parse("2026-12-16"), ciclo.proximoLembrete());
    }

    @Test
    void incluiClientesAntigosSemDuplicarEIgnoraCancelados() {
        var hoje = LocalDate.parse("2026-12-08");
        var antiga = reserva(1,1,1,"2026-11-20",null,"AGENDADO");
        var ultima = reserva(2,1,1,"2026-12-03",null,"AGENDADO");
        var cancelada = reserva(3,1,1,"2026-12-07",15,"CANCELADO");
        var outro = reserva(4,1,2,"2026-11-25",null,"AGENDADO");
        var futura = reserva(5,2,1,"2026-12-10",null,"AGENDADO");
        var somenteCancelada = reserva(6,3,1,"2026-12-05",null,"CANCELADO");
        var ciclos = FidelizacaoResponseDTO.deAgendamentos(List.of(antiga, ultima, cancelada, outro, futura, somenteCancelada), hoje);
        assertEquals(List.of(4L,2L,5L), ciclos.stream().map(FidelizacaoResponseDTO::id).toList());
        assertEquals(LocalDate.parse("2026-12-03"), ciclos.get(1).ultimoAgendamentoDecorrido());
        assertTrue(ciclos.stream().allMatch(c -> c.frequenciaRetornoDias() == null && c.proximoLembrete() == null));
        assertNull(ciclos.get(2).ultimoAgendamentoDecorrido());
        assertNull(ultima.getFrequenciaRetornoDias());
    }

    @Test
    void expoeAceitacaoDoMarcoSemAtribuirFrequencia() {
        var a = reserva(1,1,1,"2026-11-23",null,"AGENDADO");
        a.setRetornoNotificadoEm(LocalDate.parse("2026-12-08").atTime(10,0));
        var ciclo = FidelizacaoResponseDTO.deAgendamentos(List.of(a), LocalDate.parse("2026-12-08")).get(0);
        assertNull(ciclo.frequenciaRetornoDias());
        assertNull(ciclo.proximoLembrete());
        assertEquals(LocalDate.parse("2026-12-08"), ciclo.ultimoAvisoAceito());
    }
    @Test
    void ultimoAvisoAceitoRenovaPrazoSemExporIdsDeClienteOuBarbeiro() {
        var a = reserva(1,1,1,"2026-12-01",15,"AGENDADO");
        a.setRetornoNotificadoEm(LocalDate.parse("2026-12-18").atTime(10,0));
        var ciclo = FidelizacaoResponseDTO.deAgendamentos(List.of(a)).get(0);
        assertEquals(LocalDate.parse("2027-01-02"), ciclo.proximoLembrete());
        assertEquals(LocalDate.parse("2026-12-18"), ciclo.ultimoAvisoAceito());
        var campos = java.util.Arrays.stream(FidelizacaoResponseDTO.class.getRecordComponents())
                .map(java.lang.reflect.RecordComponent::getName).toList();
        assertFalse(campos.contains("clienteId"));
        assertFalse(campos.contains("barbeiroId"));
    }
}
