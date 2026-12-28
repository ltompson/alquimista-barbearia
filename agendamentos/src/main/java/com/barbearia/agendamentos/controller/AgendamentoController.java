
package com.barbearia.agendamentos.controller;

import com.barbearia.agendamentos.entity.Agendamento;
import com.barbearia.agendamentos.dto.AgendamentoAdminResponseDTO;
import com.barbearia.agendamentos.dto.AgendamentoPublicoResponseDTO;
import com.barbearia.agendamentos.dto.FidelizacaoResponseDTO;
import com.barbearia.agendamentos.service.AgendamentoService;
import com.barbearia.agendamentos.service.DiaDisponivelService;
import lombok.RequiredArgsConstructor;
import org.springframework.context.ApplicationEventPublisher;
import com.barbearia.agendamentos.service.WebPushService.AgendaAlterada;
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
    private final ApplicationEventPublisher events;
    private final com.barbearia.agendamentos.service.WebPushService webPushService;

    // O service transacional já retornou: a reserva foi confirmada antes do push.
    private void notificar(Agendamento agendamento, String tipo) {
        notificar(agendamento, agendamento.getBarbeiro().getId(), tipo);
    }

    private void notificar(Agendamento agendamento, long barbeiroAnterior, String tipo) {
        try { events.publishEvent(new AgendaAlterada(agendamento.getBarbeiro().getId(), barbeiroAnterior, tipo,
                agendamento.getCliente().getNome(), agendamento.getServico().getNome(), agendamento.getBarbeiro().getNome(),
                agendamento.getDataHora(), agendamento.getDuracaoMinutos())); }
        catch (RuntimeException e) { org.slf4j.LoggerFactory.getLogger(getClass()).warn("Notificação indisponível; reserva preservada."); }
    }

    // =========================================================
    // LISTAR TODOS OS AGENDAMENTOS PERMITIDOS
    // =========================================================

    @GetMapping
    public ResponseEntity<List<AgendamentoAdminResponseDTO>> listarTodos(
            Authentication authentication) {

        String usuario = authentication.getName();

        var resultado = agendamentoService.listarPermitidos(usuario).stream()
                .map(AgendamentoAdminResponseDTO::fromEntity).toList();
        webPushService.verificarRetornosDoUsuario(usuario);
        return ResponseEntity.ok(resultado);
    }

    // =========================================================
    // LISTAR AGENDAMENTOS POR BARBEIRO
    // =========================================================

    @GetMapping("/fidelizacao")
    public ResponseEntity<List<FidelizacaoResponseDTO>> listarFidelizacao(
            Authentication authentication) {
        return ResponseEntity.ok(FidelizacaoResponseDTO.deAgendamentos(
                agendamentoService.listarPermitidos(authentication.getName())));
    }

    @GetMapping("/barbeiro/{barbeiroId}")
    public ResponseEntity<List<AgendamentoAdminResponseDTO>> listarPorBarbeiro(
            @PathVariable Long barbeiroId,
            Authentication authentication) {

        String usuario = authentication.getName();

        agendamentoService.validarAcessoAoBarbeiro(
                usuario,
                barbeiroId
        );

        var resultado = agendamentoService.listarPorBarbeiro(barbeiroId).stream()
                .map(AgendamentoAdminResponseDTO::fromEntity).toList();
        webPushService.verificarRetornosDoUsuario(usuario);
        return ResponseEntity.ok(resultado);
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

    @GetMapping("/dias-sem-horarios")
    public ResponseEntity<List<LocalDate>> getDiasSemHorarios(
            @RequestParam String inicio, @RequestParam String fim,
            @RequestParam Long barbeiroId, @RequestParam Long servicoId) {
        return ResponseEntity.ok(agendamentoService.getDiasSemHorarios(
                LocalDate.parse(inicio), LocalDate.parse(fim), barbeiroId, servicoId));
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

        // O service revalida escopo e status dentro da transação.
        long barbeiroAnterior = agendamentoService.buscarPorId(id).getBarbeiro().getId();

        Agendamento reagendado = agendamentoService.reagendar(
                        id,
                        request.barbeiroId(),
                        request.servicoId(),
                        request.dataHora(),
                        usuario);
        notificar(reagendado, barbeiroAnterior, "REAGENDADO");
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
                        request.dataHora(),
                        request.frequenciaRetornoDias());
        notificar(agendamento, "NOVO");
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
        notificar(cancelado, "CANCELADO");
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
            LocalDateTime dataHora,
            Integer frequenciaRetornoDias
    ) {
        public AgendamentoRequest(String nomeCliente, String telefoneCliente, Long barbeiroId,
                Long servicoId, LocalDateTime dataHora) {
            this(nomeCliente, telefoneCliente, barbeiroId, servicoId, dataHora, null);
        }
    }
}
