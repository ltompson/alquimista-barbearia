package com.barbearia.agendamentos.repository;

import com.barbearia.agendamentos.entity.Admin;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;
import java.util.Optional;

@Repository
public interface AdminRepository extends JpaRepository<Admin, Long> {

    Optional<Admin> findByUsuario(String usuario);

    @org.springframework.data.jpa.repository.Lock(jakarta.persistence.LockModeType.PESSIMISTIC_WRITE)
    @org.springframework.data.jpa.repository.Query("select a from Admin a where a.usuario = :usuario")
    Optional<Admin> buscarContaComLock(@org.springframework.data.repository.query.Param("usuario") String usuario);

    @org.springframework.data.jpa.repository.Lock(jakarta.persistence.LockModeType.PESSIMISTIC_WRITE)
    @org.springframework.data.jpa.repository.Query("select a from Admin a where a.id = :id")
    Optional<Admin> buscarPorIdComLock(@org.springframework.data.repository.query.Param("id") Long id);
}