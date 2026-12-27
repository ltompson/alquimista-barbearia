package com.barbearia.agendamentos.repository;

import com.barbearia.agendamentos.entity.Agendamento;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.Query;
import org.springframework.stereotype.Repository;
import org.springframework.data.repository.query.Param;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

@Repository
public interface AgendamentoRepository extends JpaRepository<Agendamento, Long> {

    @org.springframework.data.jpa.repository.Modifying
    @Query(value = """
            INSERT INTO fidelidade_correcoes
                (agendamento_id, decisao_anterior, resgate_anterior, registrado_em_anterior,
                 registrado_por_anterior, decisao_nova, resgate_novo, motivo, corrigido_em, corrigido_por)
            SELECT id, comparecimento, resgate_fidelidade, comparecimento_em,
                   comparecimento_por, :decisao, :resgate, :motivo, :agora, :usuario
            FROM agendamentos WHERE id = :id
            """, nativeQuery = true)
    int auditarCorrecao(@Param("id") Long id, @Param("decisao") String decisao,
            @Param("resgate") boolean resgate, @Param("motivo") String motivo,
            @Param("agora") LocalDateTime agora, @Param("usuario") String usuario);

    @Override
    @EntityGraph(attributePaths = {"cliente", "barbeiro", "servico"})
    List<Agendamento> findAll();

    @Override
    @EntityGraph(attributePaths = {"cliente", "barbeiro", "servico"})
    Optional<Agendamento> findById(Long id);

    @EntityGraph(attributePaths = {"cliente", "barbeiro", "servico"})
    List<Agendamento> findByBarbeiroId(Long barbeiroId);

    @EntityGraph(attributePaths = {"cliente", "barbeiro", "servico"})
    List<Agendamento> findByClienteId(Long clienteId);

    @Query("select agendamento.barbeiro.id from Agendamento agendamento where agendamento.id = :id")
    Optional<Long> findBarbeiroIdByAgendamentoId(@Param("id") Long id);

    @EntityGraph(attributePaths = {"cliente", "barbeiro", "servico"})
    List<Agendamento> findByBarbeiroIdAndDataHoraBetweenAndStatusNot(
            Long barbeiroId,
            LocalDateTime inicio,
            LocalDateTime fim,
            String status
    );

    @EntityGraph(attributePaths = {"cliente", "barbeiro", "servico"})
    List<Agendamento> findByBarbeiroIdAndDataHoraGreaterThanEqualAndDataHoraLessThanAndStatusNot(
            Long barbeiroId,
            LocalDateTime inicio,
            LocalDateTime fim,
            String status
    );
}
