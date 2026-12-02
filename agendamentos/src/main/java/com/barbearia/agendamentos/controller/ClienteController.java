package com.barbearia.agendamentos.controller;

import com.barbearia.agendamentos.entity.Cliente;
import com.barbearia.agendamentos.dto.ClienteAdminResponseDTO;
import com.barbearia.agendamentos.service.ClienteService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import java.util.List;

@RestController
@RequestMapping("/api/clientes")
@RequiredArgsConstructor
@CrossOrigin(origins = "*")
public class ClienteController {

    private final ClienteService clienteService;

    @GetMapping
    public ResponseEntity<List<ClienteAdminResponseDTO>> listar() {
        return ResponseEntity.ok(clienteService.listarTodos().stream()
                .map(ClienteAdminResponseDTO::fromEntity).toList());
    }

    @GetMapping("/{id}")
    public ResponseEntity<ClienteAdminResponseDTO> buscarPorId(@PathVariable Long id) {
        return ResponseEntity.ok(ClienteAdminResponseDTO.fromEntity(clienteService.buscarPorId(id)));
    }

    @PostMapping
    public ResponseEntity<ClienteAdminResponseDTO> salvar(@RequestBody Cliente cliente) {
        return ResponseEntity.ok(ClienteAdminResponseDTO.fromEntity(clienteService.salvar(cliente)));
    }
}
