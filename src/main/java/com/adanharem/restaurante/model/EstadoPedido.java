package com.adanharem.restaurante.model;

/**
 * Ciclo de vida de un pedido.
 *
 * <p>Antes el estado era un String libre: un PUT con cualquier texto dejaba el
 * pedido en un estado sin columna en el tablero y la tarjeta desaparecía de la
 * vista. Al modelarlo como enum, Jackson y JPA rechazan valores inválidos.
 */
public enum EstadoPedido {
    PENDIENTE,
    PREPARANDO,
    LISTO,
    ENTREGADO,
    CANCELADO;

    /** Etiqueta legible para las vistas. */
    public String getEtiqueta() {
        return switch (this) {
            case PENDIENTE -> "Pendiente";
            case PREPARANDO -> "Preparando";
            case LISTO -> "Listo";
            case ENTREGADO -> "Entregado";
            case CANCELADO -> "Cancelado";
        };
    }
}
