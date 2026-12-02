package com.barbearia.agendamentos.repository;

import com.barbearia.agendamentos.entity.BloqueioAgendamentoAfetado;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;
import java.util.Optional;

public interface BloqueioAgendamentoAfetadoRepository extends JpaRepository<BloqueioAgendamentoAfetado, Long> {
    @EntityGraph(attributePaths = {"agendamento", "agendamento.cliente", "agendamento.servico"})
    List<BloqueioAgendamentoAfetado> findByBloqueioId(Long bloqueioId);
    boolean existsByBloqueioId(Long bloqueioId);
    Optional<BloqueioAgendamentoAfetado> findByBloqueioIdAndAgendamentoId(Long bloqueioId, Long agendamentoId);
}
