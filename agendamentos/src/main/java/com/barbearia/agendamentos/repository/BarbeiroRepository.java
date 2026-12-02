package com.barbearia.agendamentos.repository;

import com.barbearia.agendamentos.entity.Barbeiro;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.Optional;

@Repository
public interface BarbeiroRepository extends JpaRepository<Barbeiro, Long> {

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select barbeiro from Barbeiro barbeiro where barbeiro.id = :id")
    Optional<Barbeiro> findByIdForUpdate(@Param("id") Long id);
}
