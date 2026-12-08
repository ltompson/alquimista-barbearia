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
        assertTrue(FidelizacaoResponseDTO.deAgendamentos(List.of(antiga,nova)).isEmpty());
        nova.setStatus("CANCELADO");
        var ciclo = FidelizacaoResponseDTO.deAgendamentos(List.of(antiga,nova)).get(0);
        assertEquals(1L,ciclo.id());
        assertEquals(LocalDate.parse("2026-12-16"), ciclo.proximoLembrete());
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
