package com.barbearia.agendamentos.controller;

import com.barbearia.agendamentos.service.BloqueioService;
import com.barbearia.agendamentos.entity.Bloqueio;
import com.barbearia.agendamentos.dto.BloqueioAdminResponseDTO;
import com.barbearia.agendamentos.dto.BloqueioRequestDTO;
import com.barbearia.agendamentos.dto.BloqueioContatoUpdateDTO;
import com.barbearia.agendamentos.dto.AgendamentoAfetadoDTO;
import org.springframework.web.bind.annotation.*;
import java.time.LocalDate;
import java.util.List;

@RestController
@RequestMapping("/api/bloqueios")
@CrossOrigin
public class BloqueioController {

    private final BloqueioService service;

    public BloqueioController(BloqueioService service) {
        this.service = service;
    }

    @PostMapping
    public BloqueioAdminResponseDTO criar(@RequestBody BloqueioRequestDTO bloqueio) {
        return service.criar(bloqueio);
    }

    @PostMapping("/previa")
    public List<AgendamentoAfetadoDTO> previa(@RequestBody BloqueioRequestDTO bloqueio) {
        return service.visualizarAfetados(bloqueio);
    }

    @GetMapping("/{id}/afetados")
    public List<AgendamentoAfetadoDTO> afetados(@PathVariable Long id) {
        return service.listarAfetados(id);
    }

    @PatchMapping("/{id}/agendamentos/{agendamentoId}/contato")
    public void atualizarContato(@PathVariable Long id, @PathVariable Long agendamentoId,
                                 @RequestBody BloqueioContatoUpdateDTO request) {
        service.atualizarContato(id, agendamentoId, request.status());
    }

    @GetMapping
    public List<BloqueioAdminResponseDTO> listar(@RequestParam String data) {
        return service.listarPorData(LocalDate.parse(data));
    }

    @GetMapping("/todos")
    public List<BloqueioAdminResponseDTO> listarTodos() {
        return service.listarTodos();
    }

    @DeleteMapping("/{id}")
    public void deletar(@PathVariable Long id) {
        service.deletar(id);
    }
}
