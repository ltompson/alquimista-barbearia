
package com.barbearia.agendamentos.controller;

import com.barbearia.agendamentos.entity.Agendamento;
import com.barbearia.agendamentos.dto.AgendamentoAdminResponseDTO;
import com.barbearia.agendamentos.dto.AgendamentoPublicoResponseDTO;
import com.barbearia.agendamentos.service.AgendamentoService;
import com.barbearia.agendamentos.service.DiaDisponivelService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.List;

@RestController
@RequestMapping("/api/agendamentos")
@RequiredArgsConstructor
@CrossOrigin(origins = "*")
public class AgendamentoController {

    private final AgendamentoService agendamentoService;
    private final DiaDisponivelService diaDisponivelService;

    // =========================================================
    // LISTAR TODOS OS AGENDAMENTOS PERMITIDOS
    // =========================================================

    @GetMapping
    public ResponseEntity<List<AgendamentoAdminResponseDTO>> listarTodos(
            Authentication authentication) {

        String usuario = authentication.getName();

        return ResponseEntity.ok(agendamentoService.listarPermitidos(usuario).stream()
                .map(AgendamentoAdminResponseDTO::fromEntity).toList());
    }

    // =========================================================
    // LISTAR AGENDAMENTOS POR BARBEIRO
    // =========================================================

    @GetMapping("/barbeiro/{barbeiroId}")
    public ResponseEntity<List<AgendamentoAdminResponseDTO>> listarPorBarbeiro(
            @PathVariable Long barbeiroId,
            Authentication authentication) {

        String usuario = authentication.getName();

        agendamentoService.validarAcessoAoBarbeiro(
                usuario,
                barbeiroId
        );

        return ResponseEntity.ok(agendamentoService.listarPorBarbeiro(barbeiroId).stream()
                .map(AgendamentoAdminResponseDTO::fromEntity).toList());
    }

    // =========================================================
    // HORÁRIOS DISPONÍVEIS
    // =========================================================

    @GetMapping("/disponiveis")
    public ResponseEntity<List<LocalTime>> getHorariosDisponiveis(
            @RequestParam String data,
            @RequestParam Long barbeiroId,
            @RequestParam Long servicoId) {

        LocalDate localDate = LocalDate.parse(data);

        List<LocalTime> horarios =
                agendamentoService.getHorariosDisponiveis(
                        localDate,
                        barbeiroId,
                        servicoId
                );

        return ResponseEntity.ok(horarios);
    }

    // =========================================================
    // VERIFICAR SE O DIA ESTÁ DISPONÍVEL
    // =========================================================

    @GetMapping("/dia-disponivel")
    public ResponseEntity<Boolean> isDiaDisponivel(
            @RequestParam String data,
            @RequestParam Long barbeiroId) {

        LocalDate localDate = LocalDate.parse(data);

        boolean disponivel =
                diaDisponivelService.isDisponivelParaBarbeiro(
                        localDate,
                        barbeiroId
                );

        return ResponseEntity.ok(disponivel);
    }

    // =========================================================
    // BUSCAR AGENDAMENTO POR ID
    // =========================================================

    @GetMapping("/{id}")
    public ResponseEntity<AgendamentoAdminResponseDTO> buscarPorId(
            @PathVariable Long id,
            Authentication authentication) {

        Agendamento agendamento =
                agendamentoService.buscarPorId(id);

        agendamentoService.validarAcessoAoBarbeiro(
                authentication.getName(),
                agendamento.getBarbeiro().getId()
        );

        return ResponseEntity.ok(AgendamentoAdminResponseDTO.fromEntity(agendamento));
    }

    // =========================================================
    // DIAS BLOQUEADOS
    // =========================================================

    @GetMapping("/dias-bloqueados")
    public ResponseEntity<List<LocalDate>> getDiasBloqueados(
            @RequestParam Long barbeiroId) {

        return ResponseEntity.ok(
                agendamentoService.getDiasBloqueados(barbeiroId)
        );
    }

    // =========================================================
    // REAGENDAR
    // =========================================================

    @PostMapping("/{id}/reagendar")
    public ResponseEntity<AgendamentoAdminResponseDTO> reagendar(
            @PathVariable Long id,
            @RequestBody AgendamentoRequest request,
            Authentication authentication) {

        String usuario = authentication.getName();

        // Busca o agendamento original.


        // Valida acesso ao barbeiro original.


        // Valida acesso ao barbeiro escolhido para o novo horário.


        Agendamento reagendado = agendamentoService.reagendar(
                        id,
                        request.barbeiroId(),
                        request.servicoId(),
                        request.dataHora(),
                        usuario);
        return ResponseEntity.ok(AgendamentoAdminResponseDTO.fromEntity(reagendado));
    }

    // =========================================================
    // CRIAR AGENDAMENTO
    // =========================================================

    @PostMapping
    public ResponseEntity<AgendamentoPublicoResponseDTO> agendar(
            @RequestBody AgendamentoRequest request) {

        Agendamento agendamento = agendamentoService.agendarParaCliente(
                        request.nomeCliente(),
                        request.telefoneCliente(),
                        request.barbeiroId(),
                        request.servicoId(),
                        request.dataHora());
        return ResponseEntity.ok(AgendamentoPublicoResponseDTO.fromEntity(agendamento));
    }

    // =========================================================
    // CANCELAR AGENDAMENTO
    // =========================================================

    @PatchMapping("/{id}/cancelar")
    public ResponseEntity<AgendamentoAdminResponseDTO> cancelar(
            @PathVariable Long id,
            Authentication authentication) {

        Agendamento cancelado = agendamentoService.cancelar(id, authentication.getName());
        return ResponseEntity.ok(AgendamentoAdminResponseDTO.fromEntity(cancelado));
    }

    // =========================================================
    // DTO DA REQUISIÇÃO
    // =========================================================

    public record AgendamentoRequest(
            String nomeCliente,
            String telefoneCliente,
            Long barbeiroId,
            Long servicoId,
            LocalDateTime dataHora
    ) {
    }
}
