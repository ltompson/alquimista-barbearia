package com.barbearia.agendamentos.service;

import com.barbearia.agendamentos.entity.Admin;
import com.barbearia.agendamentos.entity.Barbeiro;
import com.barbearia.agendamentos.repository.AdminRepository;
import com.barbearia.agendamentos.repository.BarbeiroRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class AdminServiceTest {

    @Mock
    private AdminRepository adminRepository;

    @Mock
    private PasswordEncoder passwordEncoder;

    @Mock
    private BarbeiroRepository barbeiroRepository;

    @InjectMocks
    private AdminService adminService;

    @Test
    void deveAtualizarAdminSemBarbeiroAssociado() {
        Admin admin = criarAdmin(1L, "ADMIN", null);
        Admin dados = criarDadosAtualizacao(null);

        when(adminRepository.findById(1L)).thenReturn(Optional.of(admin));
        when(adminRepository.save(any(Admin.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));

        Admin atualizado = adminService.atualizar(1L, dados);

        assertNull(atualizado.getBarbeiroId());
        assertEquals("Novo Nome", atualizado.getNome());
        assertEquals("novo.usuario", atualizado.getUsuario());
        assertEquals("ADMIN", atualizado.getRole());
        assertTrue(atualizado.getAtivo());

        verify(barbeiroRepository, never()).findById(any());
        verify(adminRepository).save(admin);
    }

    @Test
    void deveAtualizarAdminComBarbeiroAtivo() {
        Admin admin = criarAdmin(1L, "ADMIN", null);
        Admin dados = criarDadosAtualizacao(10L);

        when(adminRepository.findById(1L)).thenReturn(Optional.of(admin));
        when(barbeiroRepository.findById(10L))
                .thenReturn(Optional.of(criarBarbeiro(10L, true)));
        when(adminRepository.save(any(Admin.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));

        Admin atualizado = adminService.atualizar(1L, dados);

        assertEquals(10L, atualizado.getBarbeiroId());
        assertEquals("ADMIN", atualizado.getRole());

        verify(barbeiroRepository).findById(10L);
        verify(adminRepository).save(admin);
    }

    @Test
    void naoDeveAtualizarAdminComBarbeiroInativo() {
        Admin admin = criarAdmin(1L, "ADMIN", null);
        Admin dados = criarDadosAtualizacao(10L);

        when(adminRepository.findById(1L)).thenReturn(Optional.of(admin));
        when(barbeiroRepository.findById(10L))
                .thenReturn(Optional.of(criarBarbeiro(10L, false)));

        assertThrows(
                IllegalArgumentException.class,
                () -> adminService.atualizar(1L, dados)
        );

        verify(adminRepository, never()).save(any(Admin.class));
    }

    @Test
    void deveAtualizarFuncionarioComBarbeiroAtivo() {
        Admin admin = criarAdmin(1L, "FUNCIONARIO", 10L);
        Admin dados = criarDadosAtualizacao(20L);

        when(adminRepository.findById(1L)).thenReturn(Optional.of(admin));
        when(barbeiroRepository.findById(20L))
                .thenReturn(Optional.of(criarBarbeiro(20L, true)));
        when(adminRepository.save(any(Admin.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));

        Admin atualizado = adminService.atualizar(1L, dados);

        assertEquals(20L, atualizado.getBarbeiroId());
        assertEquals("FUNCIONARIO", atualizado.getRole());

        verify(adminRepository).save(admin);
    }

    @Test
    void naoDeveAtualizarFuncionarioSemBarbeiro() {
        Admin admin = criarAdmin(1L, "FUNCIONARIO", 10L);
        Admin dados = criarDadosAtualizacao(null);

        when(adminRepository.findById(1L)).thenReturn(Optional.of(admin));

        assertThrows(
                IllegalArgumentException.class,
                () -> adminService.atualizar(1L, dados)
        );

        verify(adminRepository, never()).save(any(Admin.class));
    }

    @Test
    void devePreservarRoleEAtivoDuranteAtualizacao() {
        Admin admin = criarAdmin(1L, "FUNCIONARIO", 10L);
        admin.setAtivo(false);

        Admin dados = criarDadosAtualizacao(20L);
        dados.setRole("ADMIN");
        dados.setAtivo(true);

        when(adminRepository.findById(1L)).thenReturn(Optional.of(admin));
        when(barbeiroRepository.findById(20L))
                .thenReturn(Optional.of(criarBarbeiro(20L, true)));
        when(adminRepository.save(any(Admin.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));

        Admin atualizado = adminService.atualizar(1L, dados);

        assertEquals("FUNCIONARIO", atualizado.getRole());
        assertFalse(atualizado.getAtivo());
    }

    @Test
    void deveCriptografarNovaSenhaQuandoInformada() {
        Admin admin = criarAdmin(1L, "ADMIN", null);
        Admin dados = criarDadosAtualizacao(null);
        dados.setSenha("novaSenha123");

        when(adminRepository.findById(1L)).thenReturn(Optional.of(admin));
        when(passwordEncoder.encode("novaSenha123"))
                .thenReturn("senhaCriptografada");
        when(adminRepository.save(any(Admin.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));

        Admin atualizado = adminService.atualizar(1L, dados);

        assertEquals("senhaCriptografada", atualizado.getSenha());
        verify(passwordEncoder).encode("novaSenha123");
    }

    @Test
    void devePreservarSenhaQuandoNaoInformada() {
        Admin admin = criarAdmin(1L, "ADMIN", null);
        admin.setSenha("hashExistente");

        Admin dados = criarDadosAtualizacao(null);
        dados.setSenha(null);

        when(adminRepository.findById(1L)).thenReturn(Optional.of(admin));
        when(adminRepository.save(any(Admin.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));

        Admin atualizado = adminService.atualizar(1L, dados);

        assertEquals("hashExistente", atualizado.getSenha());
        verifyNoInteractions(passwordEncoder);
    }

    private Admin criarAdmin(Long id, String role, Long barbeiroId) {
        Admin admin = new Admin();
        admin.setId(id);
        admin.setNome("Nome Original");
        admin.setUsuario("usuario.original");
        admin.setSenha("hashOriginal");
        admin.setRole(role);
        admin.setAtivo(true);
        admin.setBarbeiroId(barbeiroId);
        return admin;
    }

    private Admin criarDadosAtualizacao(Long barbeiroId) {
        Admin dados = new Admin();
        dados.setNome("Novo Nome");
        dados.setUsuario("novo.usuario");
        dados.setSenha(null);
        dados.setBarbeiroId(barbeiroId);
        return dados;
    }

    private Barbeiro criarBarbeiro(Long id, boolean ativo) {
        Barbeiro barbeiro = new Barbeiro();
        barbeiro.setId(id);
        barbeiro.setNome("Barbeiro Teste");
        barbeiro.setTelefone("86999999999");
        barbeiro.setAtivo(ativo);
        return barbeiro;
    }
}