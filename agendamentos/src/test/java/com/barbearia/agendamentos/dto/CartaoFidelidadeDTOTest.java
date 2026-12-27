package com.barbearia.agendamentos.dto;

import com.barbearia.agendamentos.entity.Agendamento;
import com.barbearia.agendamentos.entity.Servico;
import org.junit.jupiter.api.Test;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import static org.junit.jupiter.api.Assertions.*;

class CartaoFidelidadeDTOTest {
    private Agendamento a(String status, String comparecimento, boolean resgate) {
        var a = new Agendamento();
        a.setStatus(status); a.setComparecimento(comparecimento); a.setResgateFidelidade(resgate);
        a.setDataHora(LocalDateTime.of(2025,1,1,10,0));
        var s = new Servico(); s.setNome("Corte"); a.setServico(s);
        return a;
    }

    @Test void naoContaPendentesFaltasOuCanceladosMesmoAntigos() {
        var cartao = CartaoFidelidadeDTO.de(List.of(
                a("AGENDADO","PENDENTE",false), a("AGENDADO","NAO_REALIZADO",false),
                a("CANCELADO","REALIZADO",false), a("AGENDADO","REALIZADO",false)));
        assertEquals(1, cartao.carimbos());
        assertEquals(1L, cartao.totalRealizados());
        assertEquals(8, cartao.faltam());
        assertEquals("Corte", cartao.ultimosServicos().getFirst().nome());
    }

    @Test void novePagosLiberamPremioEResgateNaoGeraNovoCarimbo() {
        var itens = new ArrayList<Agendamento>();
        for (int i=0; i<9; i++) itens.add(a("AGENDADO","REALIZADO",false));
        var cheio = CartaoFidelidadeDTO.de(itens);
        assertEquals(9, cheio.carimbos()); assertEquals(1L, cheio.recompensasDisponiveis());
        itens.add(a("AGENDADO","REALIZADO",true));
        var novo = CartaoFidelidadeDTO.de(itens);
        assertEquals(0, novo.carimbos()); assertEquals(0L, novo.recompensasDisponiveis());
        assertEquals(10L, novo.totalRealizados());
        assertEquals(9, novo.faltam());
    }
}
