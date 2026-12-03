package com.barbearia.agendamentos.dto;

import com.barbearia.agendamentos.entity.Barbeiro;
import com.barbearia.agendamentos.entity.Cliente;
import com.barbearia.agendamentos.entity.Servico;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class DtoExposicaoTest {

    private final ObjectMapper objectMapper = new ObjectMapper();

    @Test
    void respostaPublicaDeBarbeiroNaoIncluiTelefoneOuCamposInternos() throws Exception {
        Barbeiro barbeiro = new Barbeiro();
        barbeiro.setId(4L);
        barbeiro.setNome("Barbeiro");
        barbeiro.setTelefone("86999999999");
        barbeiro.setAtivo(true);

        String json = objectMapper.writeValueAsString(BarbeiroPublicoResponseDTO.fromEntity(barbeiro));

        assertTrue(json.contains("\"id\":4"));
        assertTrue(json.contains("\"nome\":\"Barbeiro\""));
        assertFalse(json.contains("telefone"));
        assertFalse(json.contains("ativo"));
        assertFalse(json.contains("criadoEm"));
    }

    @Test
    void respostaPublicaDeDisponibilidadeNaoIncluiMotivoOuId() {
        String[] campos = java.util.Arrays.stream(DiaDisponivelPublicoResponseDTO.class.getRecordComponents())
                .map(java.lang.reflect.RecordComponent::getName)
                .toArray(String[]::new);

        assertArrayEquals(new String[]{"data", "horario"}, campos);
        assertEquals(2, DiaDisponivelPublicoResponseDTO.class.getDeclaredFields().length);
    }

    @Test
    void respostaPublicaDeServicoMantemCamposNecessariosSemEstadoInterno() throws Exception {
        Servico servico = new Servico();
        servico.setId(9L);
        servico.setNome("Corte");
        servico.setPreco(new BigDecimal("50.00"));
        servico.setDuracaoMinutos(45);
        servico.setAtivo(true);

        String json = objectMapper.writeValueAsString(ServicoPublicoResponseDTO.fromEntity(servico));

        assertTrue(json.contains("\"id\":9"));
        assertTrue(json.contains("nome"));
        assertTrue(json.contains("preco"));
        assertTrue(json.contains("duracaoMinutos"));
        assertFalse(json.contains("ativo"));
        assertFalse(json.contains("criadoEm"));
    }

    @Test
    void respostaAdministrativaDeClienteNaoIncluiIdNemTelefone() throws Exception {
        Cliente cliente = new Cliente();
        cliente.setId(18L);
        cliente.setNome("Cliente");
        cliente.setTelefone("86999999999");

        String json = objectMapper.writeValueAsString(ClienteAdminResponseDTO.fromEntity(cliente));

        assertTrue(json.contains("\"nome\":\"Cliente\""));
        assertFalse(json.contains("id"));
        assertFalse(json.contains("telefone"));
    }

    @Test
    void respostaPublicaDeAgendamentoNaoIncluiClienteNemIdentificadores() {
        String[] campos = java.util.Arrays.stream(AgendamentoPublicoResponseDTO.class.getRecordComponents())
                .map(java.lang.reflect.RecordComponent::getName)
                .toArray(String[]::new);

        assertArrayEquals(new String[]{"dataHora", "status", "duracaoMinutos"}, campos);
        assertFalse(java.util.Arrays.stream(AgendamentoAdminResponseDTO.class.getRecordComponents())
                .map(java.lang.reflect.RecordComponent::getName)
                .anyMatch("clienteId"::equals));
    }
}
