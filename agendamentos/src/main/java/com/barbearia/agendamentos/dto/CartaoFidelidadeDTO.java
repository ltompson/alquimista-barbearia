package com.barbearia.agendamentos.dto;

import com.barbearia.agendamentos.entity.Agendamento;
import java.time.LocalDate;
import java.util.Comparator;
import java.util.List;

/** Cartão individual sem telefone, identificadores nem informações administrativas. */
public record CartaoFidelidadeDTO(int carimbos, long totalRealizados, long recompensasDisponiveis,
                                  int faltam, List<ServicoRealizado> ultimosServicos) {
    public static final int CARIMBOS_POR_RECOMPENSA = 10;

    public record ServicoRealizado(String nome, LocalDate data, boolean gratuito) {}

    private static boolean realizado(Agendamento a) {
        return "AGENDADO".equals(a.getStatus()) && "REALIZADO".equals(a.getComparecimento());
    }

    public static long saldo(List<Agendamento> agendamentos) {
        long pagos = agendamentos.stream().filter(CartaoFidelidadeDTO::realizado)
                .filter(a -> !a.isResgateFidelidade()).count();
        long resgates = agendamentos.stream().filter(CartaoFidelidadeDTO::realizado)
                .filter(Agendamento::isResgateFidelidade).count();
        return Math.max(0, pagos - (long) CARIMBOS_POR_RECOMPENSA * resgates);
    }

    public static CartaoFidelidadeDTO de(List<Agendamento> agendamentos) {
        long saldo = saldo(agendamentos);
        long recompensas = saldo / CARIMBOS_POR_RECOMPENSA;
        int carimbos = recompensas > 0 ? CARIMBOS_POR_RECOMPENSA : (int) saldo;
        var servicos = agendamentos.stream().filter(CartaoFidelidadeDTO::realizado)
                .sorted(Comparator.comparing(Agendamento::getDataHora).reversed())
                .limit(5)
                .map(a -> new ServicoRealizado(a.getServico().getNome(),
                        a.getDataHora().toLocalDate(), a.isResgateFidelidade())).toList();
        return new CartaoFidelidadeDTO(carimbos, agendamentos.stream().filter(CartaoFidelidadeDTO::realizado).count(),
                recompensas, CARIMBOS_POR_RECOMPENSA-carimbos, servicos);
    }
}
