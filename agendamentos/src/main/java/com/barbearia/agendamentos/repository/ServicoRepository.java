
package com.barbearia.agendamentos.repository;

import com.barbearia.agendamentos.entity.Servico;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface ServicoRepository extends JpaRepository<Servico, Long> {

    // Busca somente serviços ativos.
    List<Servico> findByAtivoTrue();
    List<Servico> findByBarbeiroIdOrderByIdAsc(Long barbeiroId);
}
