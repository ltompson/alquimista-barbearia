
package com.barbearia.agendamentos.service;

import com.barbearia.agendamentos.dto.BarbeiroAtualizacaoDTO;
import com.barbearia.agendamentos.dto.BarbeiroCadastroDTO;
import com.barbearia.agendamentos.entity.Admin;
import com.barbearia.agendamentos.entity.Barbeiro;
import com.barbearia.agendamentos.exception.RecursoNaoEncontradoException;
import com.barbearia.agendamentos.repository.BarbeiroRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.access.AccessDeniedException;

import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class BarbeiroServiceTest {

    @Mock
    private BarbeiroRepository barbeiroRepository;

    @Mock
    private AdminService adminService;

    @InjectMocks
    private BarbeiroService barbeiroService;

    @Test
    void funcionarioPodeConsultarSomenteBarbeiroAssociado() {
        Admin funcionario = conta("FUNCIONARIO", 5L, true);
        Barbeiro barbeiro = barbeiro(5L, true);

        when(adminService.buscarPorUsuario("funcionario"))
                .thenReturn(funcionario);
        when(barbeiroRepository.findById(5L))
                .thenReturn(Optional.of(barbeiro));

        assertEquals(
                barbeiro,
                barbeiroService.buscarPorIdPermitido(5L, "funcionario")
        );

        verify(barbeiroRepository).findById(5L);
    }

    @Test
    void funcionarioNaoPodeConsultarOutroBarbeiro() {
        when(adminService.buscarPorUsuario("funcionario"))
                .thenReturn(conta("FUNCIONARIO", 5L, true));

        assertThrows(
                AccessDeniedException.class,
                () -> barbeiroService.buscarPorIdPermitido(8L, "funcionario")
        );

        verify(barbeiroRepository, never()).findById(8L);
    }

    @Test
    void contaInativaNaoPodeConsultarBarbeiro() {
        when(adminService.buscarPorUsuario("funcionario"))
                .thenReturn(conta("FUNCIONARIO", 5L, false));

        assertThrows(
                AccessDeniedException.class,
                () -> barbeiroService.buscarPorIdPermitido(5L, "funcionario")
        );

        verify(barbeiroRepository, never()).findById(5L);
    }

    @Test
    void administradorPodeConsultarQualquerBarbeiro() {
        Barbeiro barbeiro = barbeiro(8L, true);

        when(adminService.buscarPorUsuario("admin"))
                .thenReturn(conta("ADMIN", null, true));
        when(barbeiroRepository.findById(8L))
                .thenReturn(Optional.of(barbeiro));

        assertEquals(
                barbeiro,
                barbeiroService.buscarPorIdPermitido(8L, "admin")
        );
    }

    @Test
    void buscarBarbeiroInexistenteLancaExcecaoDeRecursoNaoEncontrado() {
        when(barbeiroRepository.findById(99L))
                .thenReturn(Optional.empty());

        assertThrows(
                RecursoNaoEncontradoException.class,
                () -> barbeiroService.buscarPorId(99L)
        );
    }

    @Test
    void buscarBarbeiroComIdInvalidoLancaExcecao() {
        assertThrows(
                IllegalArgumentException.class,
                () -> barbeiroService.buscarPorId(0L)
        );

        verify(barbeiroRepository, never()).findById(0L);
    }

    @Test
    void cadastrarBarbeiroAtivoNormalizaDados() {
        when(barbeiroRepository.save(any(Barbeiro.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));

        BarbeiroCadastroDTO dados = new BarbeiroCadastroDTO(
                "  Carlos Silva  ",
                "  86999999999  ",
                true
        );

        Barbeiro salvo = barbeiroService.salvar(dados);

        assertEquals("Carlos Silva", salvo.getNome());
        assertEquals("86999999999", salvo.getTelefone());
        assertTrue(salvo.getAtivo());

        verify(barbeiroRepository).save(any(Barbeiro.class));
    }

    @Test
    void permiteCadastrarBarbeiroInativo() {
        when(barbeiroRepository.save(any(Barbeiro.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));

        BarbeiroCadastroDTO dados = new BarbeiroCadastroDTO(
                "Carlos Silva",
                "86999999999",
                false
        );

        Barbeiro salvo = barbeiroService.salvar(dados);

        assertFalse(salvo.getAtivo());

        verify(barbeiroRepository).save(any(Barbeiro.class));
    }

    @Test
    void naoPermiteCadastrarBarbeiroComAtivoNulo() {
        BarbeiroCadastroDTO dados = new BarbeiroCadastroDTO(
                "Carlos Silva",
                "86999999999",
                null
        );

        assertThrows(
                IllegalArgumentException.class,
                () -> barbeiroService.salvar(dados)
        );

        verify(barbeiroRepository, never()).save(any(Barbeiro.class));
    }

    @Test
    void naoPermiteCadastrarBarbeiroSemNome() {
        BarbeiroCadastroDTO dados = new BarbeiroCadastroDTO(
                " ",
                "86999999999",
                true
        );

        assertThrows(
                IllegalArgumentException.class,
                () -> barbeiroService.salvar(dados)
        );

        verify(barbeiroRepository, never()).save(any(Barbeiro.class));
    }

    @Test
    void naoPermiteCadastrarBarbeiroSemTelefone() {
        BarbeiroCadastroDTO dados = new BarbeiroCadastroDTO(
                "Carlos Silva",
                " ",
                true
        );

        assertThrows(
                IllegalArgumentException.class,
                () -> barbeiroService.salvar(dados)
        );

        verify(barbeiroRepository, never()).save(any(Barbeiro.class));
    }

    @Test
    void atualizarBarbeiroPreservaIdEAtualizaDados() {
        Barbeiro existente = barbeiro(5L, true);

        BarbeiroAtualizacaoDTO dados = new BarbeiroAtualizacaoDTO(
                "  Carlos Atualizado  ",
                "  86988888888  ",
                false
        );

        when(barbeiroRepository.findById(5L))
                .thenReturn(Optional.of(existente));
        when(barbeiroRepository.save(existente))
                .thenReturn(existente);

        Barbeiro atualizado = barbeiroService.atualizar(5L, dados);

        assertEquals(5L, atualizado.getId());
        assertEquals("Carlos Atualizado", atualizado.getNome());
        assertEquals("86988888888", atualizado.getTelefone());
        assertFalse(atualizado.getAtivo());

        verify(barbeiroRepository).save(existente);
    }

    @Test
    void naoPermiteAtualizarComEstadoAtivoNulo() {
        BarbeiroAtualizacaoDTO dados = new BarbeiroAtualizacaoDTO(
                "Carlos",
                "86999999999",
                null
        );

        assertThrows(
                IllegalArgumentException.class,
                () -> barbeiroService.atualizar(5L, dados)
        );

        verify(barbeiroRepository, never()).findById(5L);
        verify(barbeiroRepository, never()).save(any(Barbeiro.class));
    }

    @Test
    void excluirBarbeiroAtivoRealizaExclusaoLogica() {
        Barbeiro barbeiro = barbeiro(5L, true);

        when(barbeiroRepository.findById(5L))
                .thenReturn(Optional.of(barbeiro));
        when(barbeiroRepository.save(barbeiro))
                .thenReturn(barbeiro);

        barbeiroService.deletar(5L);

        assertFalse(barbeiro.getAtivo());

        verify(barbeiroRepository).save(barbeiro);
        verify(barbeiroRepository, never()).deleteById(5L);
    }

    @Test
    void excluirBarbeiroInativoNovamenteNaoRealizaNovaGravacao() {
        Barbeiro barbeiro = barbeiro(5L, false);

        when(barbeiroRepository.findById(5L))
                .thenReturn(Optional.of(barbeiro));

        barbeiroService.deletar(5L);

        assertFalse(barbeiro.getAtivo());

        verify(barbeiroRepository, never()).save(barbeiro);
        verify(barbeiroRepository, never()).deleteById(5L);
    }

    @Test
    void excluirBarbeiroInexistenteLancaExcecao() {
        when(barbeiroRepository.findById(99L))
                .thenReturn(Optional.empty());

        assertThrows(
                RecursoNaoEncontradoException.class,
                () -> barbeiroService.deletar(99L)
        );

        verify(barbeiroRepository, never()).deleteById(99L);
    }

    private Barbeiro barbeiro(Long id, boolean ativo) {
        Barbeiro barbeiro = new Barbeiro();
        barbeiro.setId(id);
        barbeiro.setNome("Carlos Silva");
        barbeiro.setTelefone("86999999999");
        barbeiro.setAtivo(ativo);
        return barbeiro;
    }

    private Admin conta(String role, Long barbeiroId, boolean ativo) {
        Admin admin = new Admin();
        admin.setRole(role);
        admin.setBarbeiroId(barbeiroId);
        admin.setAtivo(ativo);
        return admin;
    }
}
