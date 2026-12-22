package com.adanharem.restaurante.dto;

import jakarta.validation.Valid;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import lombok.Data;

import java.util.List;

/**
 * Petición de compra que envía el carrito.
 *
 * <p>Sólo viajan identificadores y cantidades: el importe lo calcula el
 * servidor consultando el catálogo. Antes el navegador mandaba el {@code total}
 * ya sumado y el backend lo aceptaba sin verificar, de modo que bastaba con
 * editar localStorage para pagar lo que uno quisiera.
 */
@Data
public class NuevoPedidoRequest {

    @NotEmpty(message = "El carrito está vacío")
    @Valid
    private List<Item> items;

    @Valid
    private DatosCliente cliente;

    @Data
    public static class Item {
        @NotNull(message = "Falta el identificador del producto")
        private Long productoId;

        @Min(value = 1, message = "La cantidad mínima es 1")
        @jakarta.validation.constraints.Max(value = 99, message = "La cantidad máxima por producto es 99")
        private int cantidad = 1;
    }

    @Data
    public static class DatosCliente {
        private String nombre;
        private String apellido;
        private String correo;
        private String telefono;
        private String direccion;
    }
}
