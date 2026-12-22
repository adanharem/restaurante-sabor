package com.adanharem.restaurante.model;

import jakarta.persistence.*;
import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.Data;

@Data
@Entity
@Table(name = "productos_menu")
public class Producto {

    /** Como texto: ver la nota sobre unique_rowid() en {@link Mesa}. */
    @com.fasterxml.jackson.annotation.JsonFormat(shape = com.fasterxml.jackson.annotation.JsonFormat.Shape.STRING)
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @NotBlank(message = "El nombre no puede estar vacío")
    @Size(min = 2, max = 120, message = "El nombre debe tener entre 2 y 120 caracteres")
    @Column(nullable = false)
    private String name;

    @NotBlank(message = "La categoría es obligatoria")
    @Size(max = 60, message = "La categoría no puede exceder 60 caracteres")
    private String category;

    @NotNull(message = "El precio es obligatorio")
    @DecimalMin(value = "0.0", inclusive = false, message = "El precio debe ser mayor que cero")
    @DecimalMax(value = "99999.99", message = "El precio excede el máximo permitido")
    @Column(nullable = false)
    private Double price;

    @NotBlank(message = "La imagen es obligatoria")
    @Size(max = 500, message = "La ruta de la imagen es demasiado larga")
    // length explícito: la columna ya existe como varchar(500) y CockroachDB no
    // permite estrecharla de vuelta a los 255 por defecto de Hibernate.
    @Column(length = 500)
    private String image;

    @NotBlank(message = "La unidad es obligatoria")
    @Size(max = 20, message = "La unidad no puede exceder 20 caracteres")
    private String unit;

    /**
     * Ruta lista para el atributo src.
     *
     * <p>La ficha admite tanto rutas internas ("assets/pizza.png") como URLs
     * absolutas. Las plantillas anteponían "/" a ciegas y convertían una URL
     * externa en "/https://..." (imagen rota).
     */
    @Transient
    public String getImageUrl() {
        if (image == null || image.isBlank()) {
            return "/assets/placeholder.svg";
        }
        String limpia = image.trim();
        if (limpia.startsWith("http://") || limpia.startsWith("https://") || limpia.startsWith("/")) {
            return limpia;
        }
        return "/" + limpia;
    }
}
