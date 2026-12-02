package com.barbearia.agendamentos.service;

import com.barbearia.agendamentos.entity.Servico;
import com.barbearia.agendamentos.repository.ServicoRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class ServicoServiceTest {

    @Mock
    private ServicoRepository servicoRepository;

    @InjectMocks
    private ServicoService servicoService;

    @Test
    void deveCadastrarServicoComDuracaoNaoMultiplaDeTrinta() {
        Servico servico = new Servico();
        servico.setNome("Servico de teste");
        servico.setPreco(new BigDecimal("50.00"));
        servico.setDuracaoMinutos(45);

        when(servicoRepository.save(any(Servico.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));

        Servico salvo = servicoService.salvar(servico);

        assertEquals(45, salvo.getDuracaoMinutos());
    }
}
