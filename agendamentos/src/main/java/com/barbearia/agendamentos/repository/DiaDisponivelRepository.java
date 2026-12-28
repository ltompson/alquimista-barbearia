
package com.barbearia.agendamentos.repository;

import com.barbearia.agendamentos.entity.DiaDisponivel;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;

@Repository
public interface DiaDisponivelRepository
        extends JpaRepository<DiaDisponivel, Long> {

    // Busca todas as disponibilidades de uma data.
    List<DiaDisponivel> findByData(LocalDate data);

    // Busca disponibilidades de um barbeiro.
    List<DiaDisponivel> findByBarbeiroId(Long barbeiroId);

    // Busca disponibilidades de um barbeiro em uma data.
    List<DiaDisponivel> findByDataAndBarbeiroId(
            LocalDate data,
            Long barbeiroId
    );

    // Verifica se existe alguma disponibilidade na data.
    boolean existsByDataAndBarbeiroId(
            LocalDate data,
            Long barbeiroId
    );

    // Verifica se determinado horário foi liberado.
    boolean existsByDataAndHorarioAndBarbeiroId(
            LocalDate data,
            LocalTime horario,
            Long barbeiroId
    );

    // Verifica se o dia inteiro foi liberado.
    boolean existsByDataAndBarbeiroIdAndHorarioIsNull(
            LocalDate data,
            Long barbeiroId
    );

    // Busca somente os horários específicos liberados.
    List<DiaDisponivel> findByDataAndBarbeiroIdAndHorarioIsNotNull(
            LocalDate data,
            Long barbeiroId
    );

    // Verifica duplicidade de liberação para o mesmo horário.
    boolean existsByDataAndBarbeiroIdAndHorario(
            LocalDate data,
            Long barbeiroId,
            LocalTime horario
    );
    List<DiaDisponivel> findByBarbeiroIdAndDataBetween(Long barbeiroId, LocalDate inicio, LocalDate fim);
}
