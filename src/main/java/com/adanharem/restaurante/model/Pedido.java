package com.adanharem.restaurante.model;

import jakarta.persistence.*;
import lombok.Data;

import java.time.LocalDateTime;

@Data
@Entity
@Table(name = "pedidos")
public class Pedido {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    /**
     * Importe calculado en el servidor a partir del catálogo. Nunca se toma el
     * total que envía el navegador: el carrito vive en localStorage y es
     * manipulable por el cliente.
     */
    @Column(nullable = false)
    private Double total = 0.0;

    @Column(nullable = false)
    private LocalDateTime fecha = LocalDateTime.now();

    @Column(columnDefinition = "TEXT")
    private String detalles;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private EstadoPedido estado = EstadoPedido.PENDIENTE;

    /**
     * CascadeType.PERSIST (y no ALL): al eliminar un pedido el cliente debe
     * seguir existiendo. Con ALL, borrar un pedido arrastraba al cliente y
     * rompía el historial del resto de sus pedidos.
     */
    @ManyToOne(cascade = CascadeType.PERSIST, fetch = FetchType.EAGER)
    @JoinColumn(name = "cliente_id")
    private Cliente cliente;

    /** Fecha formateada, tolerante a nulos, para las plantillas. */
    @Transient
    public String getFechaTexto() {
        return fecha == null
            ? "—"
            : fecha.format(java.time.format.DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm"));
    }
}
