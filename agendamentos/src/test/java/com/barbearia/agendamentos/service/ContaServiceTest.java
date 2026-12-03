package com.barbearia.agendamentos.service;

import com.barbearia.agendamentos.entity.Admin;
import com.barbearia.agendamentos.repository.AdminRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;

import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class ContaServiceTest {
    private final AdminRepository repository = mock(AdminRepository.class);
    private final BCryptPasswordEncoder encoder = new BCryptPasswordEncoder(4);
    private final ContaService contas = new ContaService(repository, encoder);
    private final String atual = "senha-ficticia-atual";
    private final String nova = "senha-ficticia-nova";
    private Admin admin;

    @BeforeEach
    void preparar() {
        admin = new Admin();
        admin.setUsuario("equipe");
        admin.setRole("ADMIN");
        admin.setAtivo(true);
        admin.setSenha(encoder.encode(atual));
        when(repository.buscarContaComLock("equipe")).thenReturn(Optional.of(admin));
        when(repository.save(any(Admin.class))).thenAnswer(i -> i.getArgument(0));
    }

    @Test
    void trocaExigeSenhaAtualEInvalidaCodigo() {
        String codigo = contas.gerarCodigo("equipe", atual);
        String hashAntes = admin.getSenha();
        assertThrows(IllegalArgumentException.class, () -> contas.alterarSenha("equipe", "errada", nova));
        assertEquals(hashAntes, admin.getSenha());
        contas.alterarSenha("equipe", atual, nova);
        assertTrue(encoder.matches(nova, admin.getSenha()));
        assertNull(admin.getCodigoRecuperacaoHash());
        assertThrows(IllegalArgumentException.class, () -> contas.recuperarSenha("equipe", codigo, atual));
    }

    @Test
    void codigoAleatorioDeUsoUnicoNaoArmazenaTextoPuro() {
        String codigo = contas.gerarCodigo("equipe", atual);
        assertEquals(43, codigo.length());
        assertEquals(64, admin.getCodigoRecuperacaoHash().length());
        assertNotEquals(codigo, admin.getCodigoRecuperacaoHash());
        String segundo = contas.gerarCodigo("equipe", atual);
        assertNotEquals(codigo, segundo);
        assertThrows(IllegalArgumentException.class, () -> contas.recuperarSenha("equipe", codigo, nova));
        contas.recuperarSenha("equipe", segundo, nova);
        assertTrue(encoder.matches(nova, admin.getSenha()));
        assertNull(admin.getCodigoRecuperacaoHash());
        assertThrows(IllegalArgumentException.class, () -> contas.recuperarSenha("equipe", segundo, atual));
    }

    @Test
    void codigoNaoFuncionaAposResetPorOutroAdmin() {
        String codigo = contas.gerarCodigo("equipe", atual);
        admin.setSenha(encoder.encode(nova));
        assertThrows(IllegalArgumentException.class, () -> contas.recuperarSenha("equipe", codigo, atual));
    }

    @Test
    void contaInativaNaoPodeRecuperarEUsuarioDesconhecidoRecebeMesmoErro() {
        String codigo = contas.gerarCodigo("equipe", atual);
        admin.setAtivo(false);
        var erro1 = assertThrows(IllegalArgumentException.class, () -> contas.recuperarSenha("equipe", codigo, nova));
        var erro2 = assertThrows(IllegalArgumentException.class, () -> contas.recuperarSenha("desconhecido", codigo, nova));
        assertEquals(erro1.getMessage(), erro2.getMessage());
    }

    @Test
    void rejeitaSenhaFracaOuAcimaDoLimiteBCrypt() {
        assertThrows(IllegalArgumentException.class, () -> contas.alterarSenha("equipe", atual, "curta"));
        assertThrows(IllegalArgumentException.class, () -> contas.alterarSenha("equipe", atual, "é".repeat(37)));
        assertThrows(IllegalArgumentException.class, () -> contas.alterarSenha("equipe", atual, atual));
        assertTrue(encoder.matches(atual, admin.getSenha()));
    }

    @Test
    void novoAdminTemCredencialPropriaESemVinculo() {
        Admin novo = contas.criarAdministrador("equipe", atual, "Manutenção", "manutencao.teste", nova);
        assertEquals("ADMIN", novo.getRole());
        assertNull(novo.getBarbeiroId());
        assertEquals("manutencao.teste", novo.getUsuario());
        assertTrue(encoder.matches(nova, novo.getSenha()));
        assertTrue(encoder.matches(atual, admin.getSenha()));
    }

    @Test
    void funcionarioNaoCriaAdminNemMesmoComSenhaCorreta() {
        admin.setRole("FUNCIONARIO");
        assertThrows(AccessDeniedException.class, () -> contas.criarAdministrador("equipe", atual, "Teste", "teste", nova));
        verify(repository, never()).save(any(Admin.class));
    }

    @Test
    void exigeSenhaAtualEDuplicidadeParaNovoAdmin() {
        assertThrows(IllegalArgumentException.class, () -> contas.criarAdministrador("equipe", "errada", "Teste", "teste", nova));
        when(repository.findByUsuario("equipe")).thenReturn(Optional.of(admin));
        assertThrows(IllegalArgumentException.class, () -> contas.criarAdministrador("equipe", atual, "Teste", "equipe", nova));
        verify(repository, never()).save(any(Admin.class));
    }
}
