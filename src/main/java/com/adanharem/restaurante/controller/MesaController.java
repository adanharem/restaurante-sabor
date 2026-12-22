package com.adanharem.restaurante.controller;

import com.adanharem.restaurante.model.EstadoMesa;
import com.adanharem.restaurante.model.Mesa;
import com.adanharem.restaurante.repository.MesaRepository;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;

import java.security.Principal;
import java.util.List;
import java.util.Map;
import java.util.Optional;

@RestController
@RequestMapping("/api/mesas")
public class MesaController {

    private final MesaRepository mesaRepository;

    public MesaController(MesaRepository mesaRepository) {
        this.mesaRepository = mesaRepository;
    }

    @GetMapping
    public List<Mesa> getMesas() {
        return mesaRepository.findAll(org.springframework.data.domain.Sort.by("numero"));
    }

    /**
     * Reserva una mesa a nombre del usuario autenticado.
     *
     * <p>La operación es transaccional: sin ella, dos clientes que pulsaran
     * "Reservar" a la vez podían quedarse ambos con la misma mesa.
     */
    @PostMapping("/{id}/reservar")
    @PreAuthorize("isAuthenticated()")
    @Transactional
    public ResponseEntity<?> reservarMesa(@PathVariable Long id, Principal principal) {
        Optional<Mesa> optMesa = mesaRepository.findById(id);
        if (optMesa.isEmpty()) {
            return ResponseEntity.notFound().build();
        }

        Mesa mesa = optMesa.get();
        if (mesa.getEstado() != EstadoMesa.DISPONIBLE) {
            return ResponseEntity.status(HttpStatus.CONFLICT)
                .body(Map.of("error", "La mesa ya no está disponible."));
        }

        mesa.setEstado(EstadoMesa.RESERVADA);
        mesa.setReservadaPor(principal.getName());
        return ResponseEntity.ok(mesaRepository.save(mesa));
    }

    @PutMapping("/{id}/estado")
    @PreAuthorize("hasAnyRole('ADMIN', 'MESERO', 'COCINERO', 'CAJERO')")
    @Transactional
    public ResponseEntity<?> cambiarEstadoMesa(@PathVariable Long id, @RequestParam EstadoMesa estado) {
        return mesaRepository.findById(id)
            .<ResponseEntity<?>>map(mesa -> {
                mesa.setEstado(estado);
                if (estado == EstadoMesa.DISPONIBLE) {
                    mesa.setReservadaPor(null);
                }
                return ResponseEntity.ok(mesaRepository.save(mesa));
            })
            .orElseGet(() -> ResponseEntity.notFound().build());
    }

    /** Convierte un valor de estado inválido en 400 en vez de un 500. */
    @ExceptionHandler(org.springframework.web.method.annotation.MethodArgumentTypeMismatchException.class)
    public ResponseEntity<Map<String, String>> estadoInvalido() {
        return ResponseEntity.badRequest()
            .body(Map.of("error", "Estado no válido. Usa DISPONIBLE, RESERVADA u OCUPADA."));
    }
}
