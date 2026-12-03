
package com.barbearia.agendamentos.service;

import com.barbearia.agendamentos.entity.Admin;
import com.barbearia.agendamentos.entity.Barbeiro;
import com.barbearia.agendamentos.repository.AdminRepository;
import com.barbearia.agendamentos.repository.BarbeiroRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;

import org.springframework.transaction.annotation.Transactional;
import org.springframework.security.access.AccessDeniedException;

import java.util.List;

@Service
@RequiredArgsConstructor
public class AdminService {

    private final AdminRepository adminRepository;
    private final PasswordEncoder passwordEncoder;
    private final BarbeiroRepository barbeiroRepository;

    public Admin salvar(Admin admin) {

        if (admin == null) {
            throw new IllegalArgumentException(
                    "Os dados do administrador sao obrigatorios."
            );
        }

        if (admin.getNome() == null || admin.getNome().isBlank()
                || admin.getUsuario() == null || admin.getUsuario().isBlank()
                || admin.getSenha() == null || admin.getSenha().isBlank()) {
            throw new IllegalArgumentException(
                    "Nome, usuario e senha sao obrigatorios."
            );
        }

        String usuario = admin.getUsuario().trim();

        if (adminRepository.findByUsuario(usuario).isPresent()) {
            throw new IllegalArgumentException(
                    "Usuario ja cadastrado."
            );
        }

        validarBarbeiro(admin.getBarbeiroId());

        admin.setNome(admin.getNome().trim());
        admin.setUsuario(usuario);
        admin.setSenha(passwordEncoder.encode(admin.getSenha()));

        admin.setRole("FUNCIONARIO");
        admin.setAtivo(true);

        return adminRepository.save(admin);
    }

    public Admin buscarPorUsuario(String usuario) {

        if (usuario == null || usuario.isBlank()) {
            throw new IllegalArgumentException(
                    "Usuario obrigatorio."
            );
        }

        return adminRepository.findByUsuario(usuario.trim())
                .orElseThrow(() -> new UsernameNotFoundException(
                        "Usuario nao encontrado."
                ));
    }

    public List<Admin> listarTodos() {
        return adminRepository.findAll();
    }

    @Transactional
    public Admin toggleAtivo(Long id) {

        if (id == null) {
            throw new IllegalArgumentException(
                    "Identificador do administrador obrigatorio."
            );
        }

        Admin admin = adminRepository.buscarPorIdComLock(id)
                .orElseThrow(() -> new IllegalArgumentException(
                        "Admin nao encontrado."
                ));

        exigirFuncionario(admin);
        admin.setAtivo(!Boolean.TRUE.equals(admin.getAtivo()));

        return adminRepository.save(admin);
    }

    @Transactional
    public void deletar(Long id) {

        if (id == null) throw new IllegalArgumentException("Admin nao encontrado.");
        Admin admin = adminRepository.buscarPorIdComLock(id)
                .orElseThrow(() -> new IllegalArgumentException("Admin nao encontrado."));
        exigirFuncionario(admin);
        adminRepository.delete(admin);
    }

    @Transactional
    public Admin atualizar(Long id, Admin dados) {

        if (id == null) {
            throw new IllegalArgumentException(
                    "Identificador do administrador obrigatorio."
            );
        }

        if (dados == null) {
            throw new IllegalArgumentException(
                    "Os dados de atualizacao sao obrigatorios."
            );
        }

        Admin admin = adminRepository.buscarPorIdComLock(id)
                .orElseThrow(() -> new IllegalArgumentException(
                        "Admin nao encontrado."
                ));

        exigirFuncionario(admin);

        if (dados.getNome() == null || dados.getNome().isBlank()
                || dados.getUsuario() == null || dados.getUsuario().isBlank()) {
            throw new IllegalArgumentException(
                    "Nome e usuario sao obrigatorios."
            );
        }

        String novoUsuario = dados.getUsuario().trim();

        if (!admin.getUsuario().equals(novoUsuario)
                && adminRepository.findByUsuario(novoUsuario).isPresent()) {
            throw new IllegalArgumentException(
                    "Usuario ja cadastrado."
            );
        }

        validarBarbeiro(dados.getBarbeiroId());

        admin.setNome(dados.getNome().trim());
        admin.setUsuario(novoUsuario);
        admin.setBarbeiroId(dados.getBarbeiroId());

        if (dados.getSenha() != null && !dados.getSenha().isBlank()) {
            admin.setSenha(passwordEncoder.encode(dados.getSenha()));
            admin.setCodigoRecuperacaoHash(null);
        }

        return adminRepository.save(admin);
    }

    private void exigirFuncionario(Admin admin) {
        if (!"FUNCIONARIO".equals(admin.getRole())) {
            throw new AccessDeniedException("Contas administrativas são gerenciadas na seção Minha conta.");
        }
    }

    private void validarBarbeiro(Long barbeiroId) {

        if (barbeiroId == null) {
            throw new IllegalArgumentException(
                    "O barbeiro associado e obrigatorio."
            );
        }

        Barbeiro barbeiro = barbeiroRepository.findById(barbeiroId)
                .orElseThrow(() -> new IllegalArgumentException(
                        "Barbeiro nao encontrado."
                ));

        if (!Boolean.TRUE.equals(barbeiro.getAtivo())) {
            throw new IllegalArgumentException(
                    "Nao e possivel associar um funcionario a um barbeiro inativo."
            );
        }
    }
}
