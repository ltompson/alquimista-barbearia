package com.barbearia.agendamentos.service;

import com.barbearia.agendamentos.entity.Agendamento;
import com.barbearia.agendamentos.entity.Barbeiro;
import com.barbearia.agendamentos.entity.Cliente;
import com.barbearia.agendamentos.exception.RecursoNaoEncontradoException;
import com.barbearia.agendamentos.repository.AgendamentoRepository;
import com.barbearia.agendamentos.repository.ClienteRepository;
import org.junit.jupiter.api.Test;
import java.util.List;
import java.util.Optional;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;
import static org.mockito.ArgumentMatchers.anyString;

class FidelidadeServiceTest {
    @Test void linkExigeTokenOpacoEValidaTelefoneQuandoForNovaReserva() {
        var agenda=mock(AgendamentoService.class);
        var reservas=mock(AgendamentoRepository.class);
        var repo=mock(ClienteRepository.class);
        var service=new FidelidadeService(agenda,reservas,repo);
        var cliente=new Cliente(); cliente.setId(3L); cliente.setTelefone("86999990000");
        var b=new Barbeiro(); b.setId(2L);
        var a=new Agendamento(); a.setCliente(cliente); a.setBarbeiro(b);
        when(agenda.buscarPorId(1L)).thenReturn(a);
        when(repo.findByIdParaFidelidade(3L)).thenReturn(Optional.of(cliente));
        when(reservas.findByClienteId(3L)).thenReturn(List.of());
        var link=service.compartilhar(1L,"barbeiro");
        verify(agenda).validarAcessoAoBarbeiro("barbeiro",2L);
        assertEquals(43,link.token().length());
        assertEquals(64,cliente.getFidelidadeTokenHash().length());
        assertNotEquals(link.token(),cliente.getFidelidadeTokenHash());
        assertThrows(RecursoNaoEncontradoException.class, () -> service.consultar("86999990000",null));
        when(repo.findByFidelidadeTokenHash(cliente.getFidelidadeTokenHash())).thenReturn(Optional.of(cliente));
        assertEquals(0,service.consultar(link.token(),"5586999990000").carimbos());
        assertThrows(RecursoNaoEncontradoException.class, () -> service.consultar(link.token(),"11999990000"));
        cliente.setFidelidadeTokenExpiraEm(java.time.LocalDateTime.of(2000,1,1,0,0));
        assertThrows(RecursoNaoEncontradoException.class, () -> service.consultar(link.token(),null));
    }
}
