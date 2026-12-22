package com.adanharem.restaurante.controller;

import com.adanharem.restaurante.dto.NuevoPedidoRequest;
import com.adanharem.restaurante.model.EstadoPedido;
import com.adanharem.restaurante.service.PedidoService;
import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/pedidos")
public class PedidoController {

    private final PedidoService pedidoService;

    public PedidoController(PedidoService pedidoService) {
        this.pedidoService = pedidoService;
    }

    /**
     * Tablero en vivo. Devuelve un resumen sin datos personales del cliente y
     * sólo los pedidos que siguen en curso.
     */
    @GetMapping
    public List<PedidoService.PedidoResumen> obtenerPedidosActivos() {
        return pedidoService.activos().stream()
            .map(PedidoService.PedidoResumen::de)
            .toList();
    }

    /** Alta de pedido desde el carrito. Abierta a invitados. */
    @PostMapping
    public ResponseEntity<PedidoService.PedidoResumen> guardarPedido(
            @Valid @RequestBody NuevoPedidoRequest peticion) {
        return ResponseEntity.ok(PedidoService.PedidoResumen.de(pedidoService.crear(peticion)));
    }

    @PutMapping("/{id}/estado")
    public ResponseEntity<?> actualizarEstado(@PathVariable Long id,
                                              @RequestBody Map<String, String> payload) {
        EstadoPedido nuevoEstado;
        try {
            nuevoEstado = EstadoPedido.valueOf(String.valueOf(payload.get("estado")).toUpperCase());
        } catch (IllegalArgumentException | NullPointerException e) {
            return ResponseEntity.badRequest()
                .body(Map.of("error", "Estado no válido. Valores admitidos: PENDIENTE, PREPARANDO, LISTO, ENTREGADO, CANCELADO."));
        }

        return pedidoService.cambiarEstado(id, nuevoEstado)
            .<ResponseEntity<?>>map(pedido -> ResponseEntity.ok(PedidoService.PedidoResumen.de(pedido)))
            .orElseGet(() -> ResponseEntity.notFound().build());
    }

    /** Genera un pedido de prueba para el tablero (sólo personal). */
    @PostMapping("/demo")
    public ResponseEntity<PedidoService.PedidoResumen> crearDemo() {
        return ResponseEntity.ok(PedidoService.PedidoResumen.de(pedidoService.crearDemo()));
    }

    @ExceptionHandler(PedidoService.PedidoInvalidoException.class)
    public ResponseEntity<Map<String, String>> manejarPedidoInvalido(PedidoService.PedidoInvalidoException ex) {
        return ResponseEntity.badRequest().body(Map.of("error", ex.getMessage()));
    }
}
