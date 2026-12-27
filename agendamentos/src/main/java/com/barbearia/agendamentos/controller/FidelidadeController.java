package com.barbearia.agendamentos.controller;

import com.barbearia.agendamentos.dto.AgendamentoAdminResponseDTO;
import com.barbearia.agendamentos.dto.CartaoFidelidadeDTO;
import com.barbearia.agendamentos.service.AgendamentoService;
import com.barbearia.agendamentos.service.FidelidadeService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.CacheControl;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/fidelidade")
@RequiredArgsConstructor
public class FidelidadeController {
    private final AgendamentoService agenda;
    private final FidelidadeService fidelidade;

    public record ComparecimentoRequest(String decisao, boolean resgate) {}
    public record ConsultaRequest(String token, String telefoneReserva) {}

    @PatchMapping("/atendimentos/{id}")
    public ResponseEntity<AgendamentoAdminResponseDTO> comparecimento(@PathVariable Long id,
            @RequestBody ComparecimentoRequest request, Authentication auth) {
        var a = agenda.registrarComparecimento(id, request.decisao(), request.resgate(), auth.getName());
        return ResponseEntity.ok().cacheControl(CacheControl.noStore()).body(AgendamentoAdminResponseDTO.fromEntity(a));
    }

    public record CorrecaoRequest(String decisao, boolean resgate,
                                  java.time.LocalDateTime esperadoEm, String motivo) {}

    @PatchMapping("/atendimentos/{id}/correcao")
    public ResponseEntity<AgendamentoAdminResponseDTO> corrigir(@PathVariable Long id,
            @RequestBody CorrecaoRequest request, Authentication auth) {
        var a = agenda.corrigirComparecimento(id, request.decisao(), request.resgate(),
                request.esperadoEm(), request.motivo(), auth.getName());
        return ResponseEntity.ok().cacheControl(CacheControl.noStore()).body(AgendamentoAdminResponseDTO.fromEntity(a));
    }

    @GetMapping("/atendimentos/{id}/cartao")
    public ResponseEntity<CartaoFidelidadeDTO> cartao(@PathVariable Long id, Authentication auth) {
        return ResponseEntity.ok().cacheControl(CacheControl.noStore()).body(fidelidade.cartaoInterno(id, auth.getName()));
    }

    @PostMapping("/atendimentos/{id}/compartilhar")
    public ResponseEntity<FidelidadeService.Compartilhamento> compartilhar(@PathVariable Long id, Authentication auth) {
        return ResponseEntity.ok().cacheControl(CacheControl.noStore()).body(fidelidade.compartilhar(id, auth.getName()));
    }

    @PostMapping("/cartao")
    public ResponseEntity<CartaoFidelidadeDTO> consultar(@RequestBody ConsultaRequest request) {
        return ResponseEntity.ok().cacheControl(CacheControl.noStore()).body(
                fidelidade.consultar(request.token(), request.telefoneReserva()));
    }
}
