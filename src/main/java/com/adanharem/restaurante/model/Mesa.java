package com.adanharem.restaurante.model;

import com.fasterxml.jackson.annotation.JsonFormat;
import jakarta.persistence.*;
import lombok.Data;
import lombok.NoArgsConstructor;
import lombok.AllArgsConstructor;

@Data
@NoArgsConstructor
@AllArgsConstructor
@Entity
@Table(name = "mesas")
public class Mesa {

    /**
     * CockroachDB genera los identificadores con unique_rowid(): valores de 19
     * cifras, muy por encima del entero exacto más grande que maneja JavaScript
     * (9 007 199 254 740 991). Enviados como número, JSON.parse los redondeaba y
     * el navegador devolvía un identificador que no existía, de modo que toda
     * acción sobre una mesa terminaba en 404. Se serializan como texto para que
     * lleguen intactos.
     */
    @JsonFormat(shape = JsonFormat.Shape.STRING)
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, unique = true)
    private int numero;

    @Column(nullable = false)
    private int capacidad;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private EstadoMesa estado = EstadoMesa.DISPONIBLE;

    private String reservadaPor; // Nombre de usuario si está reservada
}
